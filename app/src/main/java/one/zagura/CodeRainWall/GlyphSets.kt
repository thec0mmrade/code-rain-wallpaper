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
     * `start word word … end` followed by a short blank gap.
     */
    class Words(
        val words: List<String>,
        val start: String = "",
        val end: String = "",
    ) : GlyphSource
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
    /** A few characters shown next to the set's name in settings. */
    val sample: String,
) {
    val transformed get() = rotation != 0f || mirrored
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

    val BUILT_IN = listOf(SITELEN_PONA, KATAKANA, RUNIC, OGHAM)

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

    fun resolve(context: Context, prefs: Preferences): GlyphSet {
        val id = prefs[GLYPH_SET_KEY] ?: GLYPH_SET_DEFAULT
        return BUILT_IN.firstOrNull { it.id == id } ?: SITELEN_PONA
    }
}
