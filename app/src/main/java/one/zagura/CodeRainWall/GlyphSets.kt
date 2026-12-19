package one.zagura.CodeRainWall

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.content.res.ResourcesCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File

val GLYPH_SET_KEY = stringPreferencesKey("glyphSet")
val CUSTOM_CHARS_KEY = stringPreferencesKey("customChars")
val CUSTOM_ROTATE_KEY = booleanPreferencesKey("customRotate")

const val GLYPH_SET_DEFAULT = "sitelen_pona"

/** Where the characters in a column come from. */
sealed interface GlyphSource {
    /** A random character per cell, re-rolled every 60 ms while it's the column head. */
    class Random(val chars: List<String>) : GlyphSource

    /**
     * Real text: each column spells [words] top to bottom, as a run of
     * `start word separator word … end` followed by a short blank gap.
     * Each word is drawn one character per cell.
     */
    class Words(
        val words: List<String>,
        val start: String = "",
        val separator: String = " ",
        val end: String = "",
    ) : GlyphSource {
        fun newRun(random: kotlin.random.Random): String = buildString {
            append(start)
            repeat(random.nextInt(2, 5)) {
                if (it > 0) append(separator)
                append(words[random.nextInt(words.size)])
            }
            append(end)
            repeat(random.nextInt(1, 4)) { append(' ') }
        }
    }
}

class GlyphSet(
    val id: String,
    @StringRes val name: Int,
    /** null = the platform default typeface, with the system's per-script fallback fonts. */
    val typeface: (Context) -> Typeface?,
    val source: GlyphSource,
    /** Degrees each glyph is turned clockwise inside its cell. */
    val rotation: Float = 0f,
    /** Flip each glyph horizontally (the Matrix-style mirrored katakana look). */
    val mirrored: Boolean = false,
    /** Text size as a fraction of the cell height. */
    val textScale: Float = 0.9f,
    /**
     * How fast trails fade, as the opacity (0–255) of the background painted over each
     * frame. Lower values leave longer trails. Word sets apply the same rate to the trails
     * they redraw themselves.
     */
    val trailFade: Int = DEFAULT_TRAIL_FADE,
    /** A few characters shown next to the set's name in settings. */
    val sample: String,
) {
    val transformed get() = rotation != 0f || mirrored

    companion object {
        const val DEFAULT_TRAIL_FADE = 0xdd
    }
}

private fun codePoints(first: Int, last: Int) = (first..last).map { String(Character.toChars(it)) }

object GlyphSets {

    val SITELEN_PONA = GlyphSet(
        id = "sitelen_pona",
        name = R.string.glyphs_sitelen_pona,
        typeface = { ResourcesCompat.getFont(it, R.font.nasin_nanpa) },
        source = GlyphSource.Random(codePoints(0xf1900, 0xf1987)),
        sample = codePoints(0xf1900, 0xf1904).joinToString(""),
    )

    /** Half-width katakana and digits, mirrored like the film's code rain. */
    val KATAKANA = GlyphSet(
        id = "katakana",
        name = R.string.glyphs_katakana,
        typeface = { Typeface.MONOSPACE },
        source = GlyphSource.Random(codePoints(0xff66, 0xff9d) + codePoints('0'.code, '9'.code)),
        mirrored = true,
        sample = "ｱｶｻﾀﾅ",
    )

    val RUNIC = GlyphSet(
        id = "runic",
        name = R.string.glyphs_runic,
        typeface = { null },
        source = GlyphSource.Random(codePoints(0x16a0, 0x16ea)),
        sample = "ᚠᚢᚦᚨᚱ",
    )

    /**
     * Ogham is written along a stem line, traditionally bottom to top. The Unicode glyphs
     * are drawn horizontally, so turn them counter-clockwise to stand the stem up.
     */
    val OGHAM = GlyphSet(
        id = "ogham",
        name = R.string.glyphs_ogham,
        typeface = { null },
        source = GlyphSource.Random(codePoints(0x1681, 0x169a)),
        rotation = -90f,
        sample = "ᚁᚂᚃᚄᚅ",
    )

    /**
     * Phyrexian is written top to bottom. The font's glyphs are horizontal, so each is
     * turned clockwise (as CSS `writing-mode: vertical-rl` does). Letters are 797/1000 em
     * wide; scaling the text so that width fills the cell lets them join into one line.
     */
    val PHYREXIAN = GlyphSet(
        id = "phyrexian",
        name = R.string.glyphs_phyrexian,
        typeface = { ResourcesCompat.getFont(it, R.font.phyrexian_horizontal) },
        source = GlyphSource.Words(
            words = PhyrexianWords.ALL,
            start = PhyrexianWords.LINE_START,
            separator = PhyrexianWords.WORD_SEPARATOR,
            end = PhyrexianWords.LINE_END,
        ),
        rotation = 90f,
        textScale = 1f / 0.797f,
        // Long trails, so the words in each column can be read.
        trailFade = 0x0a,
        sample = "wUDk",
    )

    val BUILT_IN = listOf(SITELEN_PONA, PHYREXIAN, KATAKANA, RUNIC, OGHAM)

    /**
     * Whether the device has a font for this set. Sets with their own font always do; sets
     * that rely on system fallback fonts are checked on API 23+ (older devices can't tell).
     */
    fun isAvailable(context: Context, set: GlyphSet): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val paint = Paint().apply { typeface = set.typeface(context) ?: Typeface.DEFAULT }
        val first = set.sample.substring(0, Character.charCount(set.sample.codePointAt(0)))
        return paint.hasGlyph(first)
    }

    const val CUSTOM_ID = "custom"

    /** Where an imported font is kept: a private copy, so it survives the original moving. */
    fun customFontFile(context: Context) = File(context.filesDir, "custom_font")

    /** Printable ASCII, used when the custom set has no characters saved. */
    val DEFAULT_CUSTOM_CHARS = (0x21..0x7e).joinToString("") { it.toChar().toString() }

    // resolve() runs on every settings change; reuse the custom set while nothing it depends
    // on has changed, so the engine doesn't reset its columns for an unrelated color edit.
    private var customKey: Triple<String, Boolean, Long>? = null
    private var customSet: GlyphSet? = null

    fun resolve(context: Context, prefs: Preferences): GlyphSet {
        val id = prefs[GLYPH_SET_KEY] ?: GLYPH_SET_DEFAULT
        if (id == CUSTOM_ID) custom(context, prefs)?.let { return it }
        return BUILT_IN.firstOrNull { it.id == id } ?: SITELEN_PONA
    }

    private fun custom(context: Context, prefs: Preferences): GlyphSet? {
        val file = customFontFile(context)
        if (!file.exists()) return null
        val chars = prefs[CUSTOM_CHARS_KEY]?.takeIf { it.isNotBlank() } ?: DEFAULT_CUSTOM_CHARS
        val rotate = prefs[CUSTOM_ROTATE_KEY] ?: false
        val key = Triple(chars, rotate, file.lastModified())
        if (key == customKey) customSet?.let { return it }
        val glyphs = splitGlyphs(chars).filter { it.isNotBlank() }.distinct()
        if (glyphs.isEmpty()) return null
        return GlyphSet(
            id = CUSTOM_ID,
            name = R.string.glyphs_custom,
            typeface = { runCatching { Typeface.createFromFile(customFontFile(it)) }.getOrNull() },
            source = GlyphSource.Random(glyphs),
            rotation = if (rotate) 90f else 0f,
            sample = glyphs.take(5).joinToString(""),
        ).also {
            customKey = key
            customSet = it
        }
    }

    /**
     * Whether [file] starts like a font Android can load (TrueType, OpenType or a collection).
     * Typeface.createFromFile() doesn't fail on other files; it quietly returns the default font.
     */
    fun looksLikeFont(file: File): Boolean {
        val magic = ByteArray(4)
        val n = runCatching { file.inputStream().use { it.read(magic) } }.getOrDefault(0)
        if (n < 4) return false
        val tag = String(magic, Charsets.ISO_8859_1)
        return tag == "\u0000\u0001\u0000\u0000" || tag == "OTTO" || tag == "true" || tag == "ttcf"
    }

    /** The printable ASCII characters [typeface] has its own glyphs for (all of them before API 23). */
    fun charsIn(typeface: Typeface): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return DEFAULT_CUSTOM_CHARS
        val paint = Paint().apply { this.typeface = typeface }
        return DEFAULT_CUSTOM_CHARS.filter { paint.hasGlyph(it.toString()) }.ifEmpty { DEFAULT_CUSTOM_CHARS }
    }
}

/** Split text into user-visible characters (code points), keeping surrogate pairs together. */
fun splitGlyphs(text: String): List<String> {
    val out = ArrayList<String>()
    var i = 0
    while (i < text.length) {
        val n = Character.charCount(text.codePointAt(i))
        out += text.substring(i, i + n)
        i += n
    }
    return out
}
