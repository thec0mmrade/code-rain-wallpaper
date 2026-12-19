package one.zagura.CodeRainWall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.launch
import one.zagura.CodeRainWall.ColorScheme
import one.zagura.CodeRainWall.ColorSchemes
import one.zagura.CodeRainWall.R
import one.zagura.CodeRainWall.RAIN_COLOR_DEFAULT
import one.zagura.CodeRainWall.RAIN_COLOR_KEY
import one.zagura.CodeRainWall.SCHEME_KEY
import one.zagura.CodeRainWall.colorSettings

/** Neutral stand-ins for the 8 ANSI colors, shown before any scheme is picked. */
private val DEFAULT_ANSI = intArrayOf(
    0xff555555.toInt(), 0xffcc3333.toInt(), 0xff33cc33.toInt(), 0xffcccc33.toInt(),
    0xff3366cc.toInt(), 0xffcc33cc.toInt(), 0xff33cccc.toInt(), 0xffdddddd.toInt(),
)

@Composable
fun SchemePicker() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val schemes = remember { ColorSchemes.all(context) }
    val prefs by remember { context.colorSettings.data }.collectAsState(initial = null)
    val rainColor = prefs?.get(RAIN_COLOR_KEY) ?: RAIN_COLOR_DEFAULT
    val current = schemes.firstOrNull { it.name == prefs?.get(SCHEME_KEY) }

    fun apply(scheme: ColorScheme?, color: Int) = scope.launch {
        context.colorSettings.edit {
            if (scheme != null) scheme.applyTo(it, color)
            else it[RAIN_COLOR_KEY] = color
        }
        context.reloadWallpaper()
    }

    SectionHeader(stringResource(R.string.color_scheme))
    // Rain color: the 8 ANSI colors of the current scheme. Changing it re-applies the scheme.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Text(stringResource(R.string.rain_color), modifier = Modifier.weight(1f))
        val palette = current?.normal ?: DEFAULT_ANSI
        for (i in 0 until 8) {
            val selected = i == rainColor
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(if (selected) 28.dp else 22.dp)
                    .background(Color(palette[i]), CircleShape)
                    .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colors.primary else Color.Black, CircleShape)
                    .clickable { apply(current, i) },
            )
        }
    }
    for (scheme in schemes) {
        SchemeRow(scheme, rainColor, isSelected = scheme == current) { apply(scheme, rainColor) }
    }
    Divider(color = Color.Black, thickness = 1.dp)
}

@Composable
private fun SchemeRow(scheme: ColorScheme, rainColor: Int, isSelected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp)
            .background(Color(scheme.background), shape)
            .border(if (isSelected) 3.dp else 1.dp, if (isSelected) MaterialTheme.colors.primary else Color.Black, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = scheme.name,
            color = Color(scheme.bright[rainColor]),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (c in scheme.normal) {
                Box(Modifier.size(width = 10.dp, height = 18.dp).background(Color(c)))
            }
        }
    }
}
