package one.zagura.CodeRainWall

import android.app.WallpaperColors
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.annotation.RequiresApi
import androidx.core.graphics.luminance
import androidx.core.graphics.toColor
import androidx.core.graphics.toXfermode
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow
import kotlin.random.Random

val Context.colorSettings by preferencesDataStore("color")

val BACKGROUND_COLOR_KEY = intPreferencesKey("cBG")
val FOREGROUND_COLOR_KEY = intPreferencesKey("cFG")
val ACCENT_COLOR_KEY = intPreferencesKey("cAccent")
val GLOW_COLOR_KEY = intPreferencesKey("cGlow")

const val BACKGROUND_COLOR_DEFAULT = 0x111111
const val FOREGROUND_COLOR_DEFAULT = 0x999999
const val ACCENT_COLOR_DEFAULT = 0xffffff
const val GLOW_COLOR_DEFAULT = 0xdddddd

/** A glyph left behind in a word set's trail: [born] is the frame it was written. */
private class TrailGlyph(val row: Int, val char: Char, val born: Int, val strong: Boolean)

class CodeRainWallService : WallpaperService() {

    // Every live engine: the real wallpaper plus any previews (wallpaper picker, lock
    // screen). Only touched on the main thread, where all engine callbacks run.
    private val engines = mutableSetOf<Engine>()

    override fun onCreateEngine() = Engine().also { engines += it }
    private val frameRate = 24

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        engines.forEach { it.loadSettings() }
        return super.onStartCommand(intent, flags, startId)
    }

    companion object {
        private const val trailBlurF = 0.05f
        private const val blurF = 0.04f
        private const val glowF = 1.2f
    }

    inner class Engine : WallpaperService.Engine() {

        private var viewWidth = 0
        private var viewHeight = 0

        private var yPositions = IntArray(0)
        private var xOffset = 0f
        private var maxI = 0
        private var waitUntil = DoubleArray(0)
        // For GlyphSource.Words: the text each column is spelling, and how far down it is.
        private var columnText = emptyArray<String>()
        private var columnPos = IntArray(0)
        private var lastRedX = 0
        private var lastRedY = 0
        private var cellWidth = 64f
        private var cellHeight = 64f

        private var clearColor = 0
        private var fullClearColor = 0
        private val charPaint = Paint().apply {
            style = Paint.Style.FILL
            textSize = cellHeight * 0.9f
            maskFilter = BlurMaskFilter(cellHeight * blurF, BlurMaskFilter.Blur.NORMAL)
        }
        private val accentTrailPaint = Paint().apply {
            style = Paint.Style.FILL
            textSize = cellHeight * 0.9f
            maskFilter = BlurMaskFilter(cellHeight * trailBlurF, BlurMaskFilter.Blur.NORMAL)
        }
        private val accentPaint = Paint().apply {
            style = Paint.Style.FILL
            textSize = cellHeight * 0.9f
            maskFilter = BlurMaskFilter(cellHeight * blurF, BlurMaskFilter.Blur.NORMAL)
        }
        private val glowPaint = Paint().apply {
            style = Paint.Style.FILL
            textSize = cellHeight * 0.9f
            maskFilter = BlurMaskFilter(cellHeight * glowF, BlurMaskFilter.Blur.NORMAL)
            xfermode = PorterDuff.Mode.ADD.toXfermode()
        }

        private val paints = listOf(charPaint, accentTrailPaint, accentPaint, glowPaint)

        private var glyphSet: GlyphSet? = null
        private val keepsTrails get() = glyphSet?.source is GlyphSource.Words

        // Word sets keep their own trails and redraw them on a fully cleared screen each
        // frame. Fading the framebuffer with a low-alpha fill (as the random sets do) stalls a
        // few 8-bit levels short of the background, which leaves smudges once trails are long.
        private var trails = emptyArray<ArrayDeque<TrailGlyph>>()
        private var frameCount = 0
        private var trailAlpha = FloatArray(0)   // opacity multiplier by age in frames
        private val glyphCache = HashMap<Char, Bitmap>()
        private val bitmapPaint = Paint()
        // Baseline offset that centres a glyph vertically on a point, for transformed sets.
        private var glyphCenterOffset = 0f

        private val drawHandler = Handler(Looper.myLooper()!!)
        private val scope = MainScope()
        private var visible = false

        init {
            loadSettings()
        }

        fun loadSettings() {
            scope.launch {
                val data = colorSettings.data.first()
                val newSet = GlyphSets.resolve(this@CodeRainWallService, data)
                if (newSet != glyphSet) {
                    glyphSet = newSet
                    val typeface = newSet.typeface(this@CodeRainWallService) ?: Typeface.DEFAULT
                    paints.forEach {
                        it.typeface = typeface
                        it.textSize = cellHeight * newSet.textScale
                    }
                    val metrics = charPaint.fontMetrics
                    glyphCenterOffset = -(metrics.ascent + metrics.descent) / 2
                    setDimensions()
                }
                val backgroundColor = (data[BACKGROUND_COLOR_KEY] ?: BACKGROUND_COLOR_DEFAULT) and 0xffffff
                val foregroundColor = (data[FOREGROUND_COLOR_KEY] ?: FOREGROUND_COLOR_DEFAULT) and 0xffffff
                val fade = newSet.trailFade
                clearColor = backgroundColor or (fade shl 24)
                fullClearColor = backgroundColor or 0xff000000.toInt()
                charPaint.color = foregroundColor or 0x88000000.toInt()
                accentTrailPaint.color = foregroundColor or 0xff000000.toInt()
                accentPaint.color = (data[ACCENT_COLOR_KEY] ?: ACCENT_COLOR_DEFAULT) or 0xff000000.toInt()
                glowPaint.color = (data[GLOW_COLOR_KEY] ?: GLOW_COLOR_DEFAULT) or 0xff000000.toInt()
                val decay = 1f - fade / 255f
                val frames = ceil(ln(1f / 255f) / ln(decay)).toInt()
                trailAlpha = FloatArray(frames + 1) { decay.pow(it) }
                rebuildGlyphCache(foregroundColor)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    notifyColorsChanged()
                }
            }
        }

        private fun setDimensions() {
            val cells = viewWidth / cellWidth
            yPositions = IntArray(cells.toInt())
            waitUntil = DoubleArray(cells.toInt())
            columnText = Array(cells.toInt()) { "" }
            columnPos = IntArray(cells.toInt())
            trails = Array(cells.toInt()) { ArrayDeque() }
            xOffset = (cells % 1) * cellWidth
            maxI = (viewHeight / cellHeight).toInt()
        }

        private fun fullClear(holder: SurfaceHolder) {
            val canvas = holder.lockCanvas() ?: return
            canvas.drawColor(fullClearColor)
            holder.unlockCanvasAndPost(canvas)
        }

        private fun clear(canvas: Canvas) =
            canvas.drawColor(if (keepsTrails) fullClearColor else clearColor)

        /** Pre-render every character a word set uses, blurred, in the foreground color. */
        private fun rebuildGlyphCache(foregroundColor: Int) {
            glyphCache.clear()
            val source = glyphSet?.source as? GlyphSource.Words ?: return
            val paint = Paint(charPaint).apply { color = foregroundColor or 0xff000000.toInt() }
            val chars = (source.words.joinToString("") + source.start + source.separator + source.end)
                .toSet() - ' '
            val w = (cellWidth * 2).toInt()
            val h = (cellHeight * 2).toInt()
            for (c in chars) {
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                drawGlyph(Canvas(bitmap), c.toString(), w / 2f, h / 2f, paint)
                glyphCache[c] = bitmap
            }
        }

        private fun drawCached(canvas: Canvas, glyph: TrailGlyph, column: Int, alpha: Float) {
            val bitmap = glyphCache[glyph.char] ?: return
            bitmapPaint.alpha = ((if (glyph.strong) 0xff else 0x88) * alpha).toInt()
            canvas.drawBitmap(
                bitmap,
                xOffset + (column + 0.5f) * cellWidth - bitmap.width / 2f,
                (glyph.row + 0.5f) * cellHeight - bitmap.height / 2f,
                bitmapPaint,
            )
        }

        private fun drawTrails(canvas: Canvas) {
            val maxAge = trailAlpha.size - 1
            for (i in trails.indices) {
                val trail = trails[i]
                while (trail.isNotEmpty() && frameCount - trail.first().born > maxAge)
                    trail.removeFirst()
                for (glyph in trail)
                    drawCached(canvas, glyph, i, trailAlpha[frameCount - glyph.born])
            }
        }

        private fun draw(canvas: Canvas) {
            if (keepsTrails) drawTrails(canvas)
            frameCount++
            for (i in yPositions.indices) {
                val text = glyphAt(i)
                val paint = if (abs(lastRedY + lastRedX - i - yPositions[i]) > 3) {
                    lastRedX = i
                    lastRedY = yPositions[i]
                    charPaint
                } else accentPaint
                if (System.currentTimeMillis() - waitUntil[i] > 0) {
                    val trailPaint = if (paint == accentPaint)
                        accentTrailPaint
                    else charPaint
                    if (Random.nextFloat () > 0.3) {
                        waitUntil[i] = 0.0
                        if (!keepsTrails) drawText(canvas, text, i, trailPaint)
                        else if (text.isNotEmpty()) {
                            val glyph = TrailGlyph(yPositions[i], text[0], frameCount, trailPaint == accentTrailPaint)
                            trails[i].addLast(glyph)
                            drawCached(canvas, glyph, i, 1f)
                        }
                        if (yPositions[i] > maxI) {
                            yPositions[i] = 0
                            columnText[i] = ""
                        } else {
                            yPositions[i]++
                            columnPos[i]++
                        }
                    } else
                        waitUntil[i] = System.currentTimeMillis() + Random.nextDouble() * 1200 + 300
                } else {
                    if (paint == accentPaint)
                        drawText(canvas, text, i, glowPaint)
                    drawText(canvas, text, i, paint)
                }
            }
        }

        private fun glyphAt(i: Int): String = when (val source = glyphSet?.source) {
            is GlyphSource.Random -> source.chars[
                (Random((System.currentTimeMillis().toInt() / 60) xor i).nextFloat() * source.chars.size).toInt()
            ]
            is GlyphSource.Words -> {
                if (columnPos[i] >= columnText[i].length) {
                    columnText[i] = source.newRun(Random)
                    columnPos[i] = 0
                }
                val c = columnText[i][columnPos[i]]
                if (c == ' ') "" else c.toString()
            }
            null -> ""
        }

        private fun drawText(canvas: Canvas, text: String, i: Int, paint: Paint) {
            if (text.isEmpty()) return
            val set = glyphSet
            if (set == null || !(set.transformed || keepsTrails)) {
                canvas.drawText(text, xOffset + i * cellWidth, (yPositions[i] + 1) * cellHeight, paint)
                return
            }
            drawGlyph(canvas, text, xOffset + (i + 0.5f) * cellWidth, (yPositions[i] + 0.5f) * cellHeight, paint)
        }

        /** Draw a glyph centred on (cx, cy), with the set's rotation and mirroring. */
        private fun drawGlyph(canvas: Canvas, text: String, cx: Float, cy: Float, paint: Paint) {
            val set = glyphSet ?: return
            canvas.save()
            canvas.translate(cx, cy)
            if (set.rotation != 0f) canvas.rotate(set.rotation)
            if (set.mirrored) canvas.scale(-1f, 1f)
            canvas.drawText(text, -paint.measureText(text) / 2, glyphCenterOffset, paint)
            canvas.restore()
        }

        // A single instance: Handler.removeCallbacks matches by identity, and every
        // `::frame` expression would create a new Runnable that never matches.
        private val frameRunnable = Runnable { frame() }

        // Frames are scheduled on a fixed clock so drawing time doesn't add to the
        // interval. maxOf() resyncs after a pause or a frame that ran long.
        private var nextFrameAt = 0L

        private fun frame() {
            drawHandler.removeCallbacks(frameRunnable)
            val holder = surfaceHolder
            val canvas = holder.lockCanvas() ?: return
            clear(canvas)
            draw(canvas)
            holder.unlockCanvasAndPost(canvas)
            if (visible) {
                nextFrameAt = maxOf(nextFrameAt + 1000L / frameRate, SystemClock.uptimeMillis())
                drawHandler.postAtTime(frameRunnable, nextFrameAt)
            }
        }

        override fun onDestroy() {
            engines -= this
            scope.cancel()
            drawHandler.removeCallbacks(frameRunnable)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) frame()
            else drawHandler.removeCallbacks(frameRunnable)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            loadSettings()
            setDimensions()
            fullClear(holder)
            frame()
        }

        override fun onSurfaceChanged(
            holder: SurfaceHolder,
            format: Int, width: Int, height: Int
        ) {
            viewWidth = width
            viewHeight = height
            loadSettings()
            setDimensions()
            fullClear(holder)
            frame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder?) {
            visible = false
            drawHandler.removeCallbacks(frameRunnable)
        }

        @RequiresApi(Build.VERSION_CODES.O_MR1)
        override fun onComputeColors(): WallpaperColors {
            val background = fullClearColor
            val foreground = charPaint.color or 0xff000000.toInt()
            val accent = accentPaint.color
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) WallpaperColors(
                background.toColor(),
                foreground.toColor(),
                accent.toColor(),
                if (background.luminance < 0.3f) WallpaperColors.HINT_SUPPORTS_DARK_THEME
                else WallpaperColors.HINT_SUPPORTS_DARK_TEXT
            ) else WallpaperColors(
                background.toColor(),
                foreground.toColor(),
                accent.toColor(),
            )
        }
    }
}