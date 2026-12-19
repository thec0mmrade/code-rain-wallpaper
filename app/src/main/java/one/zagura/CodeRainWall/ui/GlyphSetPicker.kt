package one.zagura.CodeRainWall.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.RadioButton
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import one.zagura.CodeRainWall.CodeRainWallService
import one.zagura.CodeRainWall.GLYPH_SET_DEFAULT
import one.zagura.CodeRainWall.GLYPH_SET_KEY
import one.zagura.CodeRainWall.GlyphSet
import one.zagura.CodeRainWall.GlyphSets
import one.zagura.CodeRainWall.R
import one.zagura.CodeRainWall.colorSettings

@Composable
fun SectionHeader(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colors.primary,
        fontSize = 14.sp,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 4.dp),
    )
}

/** Tell every running wallpaper engine to reload its settings. */
fun Context.reloadWallpaper() {
    startService(Intent(this, CodeRainWallService::class.java))
}

@Composable
fun GlyphSetPicker() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selected by remember {
        context.colorSettings.data.map { it[GLYPH_SET_KEY] ?: GLYPH_SET_DEFAULT }
    }.collectAsState(initial = GLYPH_SET_DEFAULT)
    val sets = remember { GlyphSets.BUILT_IN.filter { GlyphSets.isAvailable(context, it) } }

    SectionHeader(stringResource(R.string.symbols))
    for (set in sets) {
        GlyphSetRow(set, selected == set.id) {
            scope.launch {
                context.colorSettings.edit { it[GLYPH_SET_KEY] = set.id }
                context.reloadWallpaper()
            }
        }
    }
    Divider(color = Color.Black, thickness = 1.dp)
}

@Composable
private fun GlyphSetRow(set: GlyphSet, isSelected: Boolean, onSelect: () -> Unit) {
    val context = LocalContext.current
    val fontFamily = remember(set.id) {
        set.typeface(context)?.let { FontFamily(Typeface(it)) } ?: FontFamily.Default
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        RadioButton(selected = isSelected, onClick = onSelect)
        Text(
            text = stringResource(set.name),
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        Row(modifier = Modifier.padding(end = 12.dp)) {
            for (glyph in set.sampleGlyphs()) {
                Text(
                    text = glyph,
                    fontFamily = fontFamily,
                    fontSize = 22.sp,
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .rotate(set.rotation)
                        .scale(scaleX = if (set.mirrored) -1f else 1f, scaleY = 1f),
                )
            }
        }
    }
}

private fun GlyphSet.sampleGlyphs(): List<String> {
    val out = ArrayList<String>()
    var i = 0
    while (i < sample.length) {
        val n = Character.charCount(sample.codePointAt(i))
        out += sample.substring(i, i + n)
        i += n
    }
    return out
}
