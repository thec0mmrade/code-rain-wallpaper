package one.zagura.CodeRainWall

import android.content.Context
import android.graphics.Typeface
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

    val BUILT_IN = listOf(SITELEN_PONA)

    fun resolve(context: Context, prefs: Preferences): GlyphSet {
        val id = prefs[GLYPH_SET_KEY] ?: GLYPH_SET_DEFAULT
        return BUILT_IN.firstOrNull { it.id == id } ?: SITELEN_PONA
    }
}
