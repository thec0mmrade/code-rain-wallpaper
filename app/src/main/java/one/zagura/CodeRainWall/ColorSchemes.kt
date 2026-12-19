package one.zagura.CodeRainWall

import android.content.Context
import android.graphics.Color
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.json.JSONObject

/** Which of a scheme's 8 ANSI colors the rain uses (0 black … 7 white). */
val RAIN_COLOR_KEY = intPreferencesKey("rainColor")
/** Name of the last applied scheme; cleared when a color is edited by hand. */
val SCHEME_KEY = stringPreferencesKey("scheme")

const val RAIN_COLOR_DEFAULT = 2 // green

/** A terminal color scheme from iTerm2-Color-Schemes (see tools/gen_schemes.py). */
class ColorScheme(
    val name: String,
    val background: Int,
    /** The 8 normal ANSI colors: black, red, green, yellow, blue, purple, cyan, white. */
    val normal: IntArray,
    /** The 8 bright ANSI colors, in the same order. */
    val bright: IntArray,
) {
    /**
     * Write this scheme into the wallpaper colors: the scheme's background, the trail in the
     * normal shade of the chosen rain color, and the head and glow in its bright shade.
     */
    fun applyTo(prefs: MutablePreferences, rainColor: Int) {
        prefs[BACKGROUND_COLOR_KEY] = background and 0xffffff
        prefs[FOREGROUND_COLOR_KEY] = normal[rainColor] and 0xffffff
        prefs[ACCENT_COLOR_KEY] = bright[rainColor] and 0xffffff
        prefs[GLOW_COLOR_KEY] = bright[rainColor] and 0xffffff
        prefs[RAIN_COLOR_KEY] = rainColor
        prefs[SCHEME_KEY] = name
    }
}

object ColorSchemes {
    private var cached: List<ColorScheme>? = null

    fun all(context: Context): List<ColorScheme> = cached ?: load(context).also { cached = it }

    private fun load(context: Context): List<ColorScheme> {
        val json = context.assets.open("schemes.json").bufferedReader().use { it.readText() }
        val list = JSONObject(json).getJSONArray("schemes")
        return (0 until list.length()).map { i ->
            val o = list.getJSONObject(i)
            val normal = o.getJSONArray("normal")
            val bright = o.getJSONArray("bright")
            ColorScheme(
                name = o.getString("name"),
                background = Color.parseColor(o.getString("background")),
                normal = IntArray(8) { Color.parseColor(normal.getString(it)) },
                bright = IntArray(8) { Color.parseColor(bright.getString(it)) },
            )
        }
    }
}
