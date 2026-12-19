package one.zagura.CodeRainWall.ui

import android.content.Context
import android.content.Intent
import android.graphics.Typeface as AndroidTypeface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.RadioButton
import androidx.compose.material.Switch
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zagura.CodeRainWall.CUSTOM_CHARS_KEY
import one.zagura.CodeRainWall.CUSTOM_ROTATE_KEY
import one.zagura.CodeRainWall.CodeRainWallService
import one.zagura.CodeRainWall.GLYPH_SET_DEFAULT
import one.zagura.CodeRainWall.GLYPH_SET_KEY
import one.zagura.CodeRainWall.GlyphSet
import one.zagura.CodeRainWall.GlyphSets
import one.zagura.CodeRainWall.R
import one.zagura.CodeRainWall.colorSettings
import one.zagura.CodeRainWall.splitGlyphs
import java.io.File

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

private suspend fun Context.editSettings(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
    colorSettings.edit(block)
    reloadWallpaper()
}

/**
 * Copy the font at [uri] into private storage. Returns the characters to use by default,
 * or null when the file isn't a font Android can load.
 */
private fun importFont(context: Context, uri: Uri): String? {
    val tmp = File(context.cacheDir, "font_import")
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            tmp.outputStream().use { input.copyTo(it) }
        } ?: return null
        if (!GlyphSets.looksLikeFont(tmp)) return null
        val typeface = runCatching { AndroidTypeface.createFromFile(tmp) }.getOrNull() ?: return null
        val chars = GlyphSets.charsIn(typeface)
        val dest = GlyphSets.customFontFile(context)
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
        }
        // Bump the timestamp so a re-import of a file with the same name still counts as new.
        dest.setLastModified(System.currentTimeMillis())
        return chars
    } catch (e: Exception) {
        return null
    } finally {
        tmp.delete()
    }
}

@Composable
fun GlyphSetPicker() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by remember { context.colorSettings.data }.collectAsState(initial = null)
    val selected = prefs?.get(GLYPH_SET_KEY) ?: GLYPH_SET_DEFAULT
    val sets = remember { GlyphSets.BUILT_IN.filter { GlyphSets.isAvailable(context, it) } }

    // Bumped after each import so anything showing the custom font reloads it.
    var fontVersion by remember { mutableIntStateOf(0) }
    val hasCustomFont = remember(fontVersion) { GlyphSets.customFontFile(context).exists() }

    val pickFont = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val chars = withContext(Dispatchers.IO) { importFont(context, uri) }
            if (chars == null) {
                Toast.makeText(context, R.string.font_invalid, Toast.LENGTH_LONG).show()
                return@launch
            }
            fontVersion++
            context.editSettings {
                it[GLYPH_SET_KEY] = GlyphSets.CUSTOM_ID
                it[CUSTOM_CHARS_KEY] = chars
            }
        }
    }
    val launchPicker = {
        pickFont.launch(arrayOf(
            "font/*", "application/font-sfnt", "application/x-font-ttf", "application/x-font-otf",
            "application/vnd.ms-opentype", "application/octet-stream",
        ))
    }

    SectionHeader(stringResource(R.string.symbols))
    for (set in sets) {
        GlyphSetRow(set, selected == set.id) {
            scope.launch { context.editSettings { it[GLYPH_SET_KEY] = set.id } }
        }
    }
    CustomFontRow(
        prefs = prefs,
        isSelected = selected == GlyphSets.CUSTOM_ID,
        hasFont = hasCustomFont,
        fontVersion = fontVersion,
        onSelect = {
            if (hasCustomFont) scope.launch { context.editSettings { it[GLYPH_SET_KEY] = GlyphSets.CUSTOM_ID } }
            else launchPicker()
        },
        onChooseFont = launchPicker,
    )
    Divider(color = Color.Black, thickness = 1.dp)
}

@Composable
private fun GlyphSetRow(set: GlyphSet, isSelected: Boolean, onSelect: () -> Unit) {
    val context = LocalContext.current
    val fontFamily = remember(set.id) {
        set.typeface(context)?.let { FontFamily(Typeface(it)) } ?: FontFamily.Default
    }
    SetRow(stringResource(set.name), isSelected, onSelect) {
        GlyphSample(set.sample, fontFamily, set.rotation, set.mirrored)
    }
}

@Composable
private fun SetRow(name: String, isSelected: Boolean, onSelect: () -> Unit, sample: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        RadioButton(selected = isSelected, onClick = onSelect)
        Text(text = name, modifier = Modifier.weight(1f).padding(start = 4.dp))
        Row(modifier = Modifier.padding(end = 12.dp)) { sample() }
    }
}

@Composable
private fun GlyphSample(sample: String, fontFamily: FontFamily, rotation: Float, mirrored: Boolean) {
    for (glyph in splitGlyphs(sample)) {
        Text(
            text = glyph,
            fontFamily = fontFamily,
            fontSize = 22.sp,
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .rotate(rotation)
                .scale(scaleX = if (mirrored) -1f else 1f, scaleY = 1f),
        )
    }
}

@Composable
private fun CustomFontRow(
    prefs: Preferences?,
    isSelected: Boolean,
    hasFont: Boolean,
    fontVersion: Int,
    onSelect: () -> Unit,
    onChooseFont: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fontFamily = remember(fontVersion, hasFont) {
        if (!hasFont) null
        else runCatching { AndroidTypeface.createFromFile(GlyphSets.customFontFile(context)) }
            .getOrNull()?.let { FontFamily(Typeface(it)) }
    }
    val savedChars = prefs?.get(CUSTOM_CHARS_KEY) ?: GlyphSets.DEFAULT_CUSTOM_CHARS
    val rotate = prefs?.get(CUSTOM_ROTATE_KEY) ?: false

    SetRow(stringResource(R.string.glyphs_custom), isSelected, onSelect) {
        if (fontFamily != null) GlyphSample(splitGlyphs(savedChars).take(5).joinToString(""), fontFamily, if (rotate) 90f else 0f, false)
        else Text(stringResource(R.string.choose_font), color = MaterialTheme.colors.primary)
    }
    if (!isSelected || !hasFont) return

    // Local text state so typing isn't interrupted by the round trip through the settings store.
    var chars by remember(fontVersion, prefs != null) { mutableStateOf(savedChars) }
    Column(modifier = Modifier.padding(start = 64.dp, end = 24.dp, bottom = 12.dp)) {
        OutlinedTextField(
            value = chars,
            onValueChange = { value ->
                chars = value
                scope.launch { context.editSettings { it[CUSTOM_CHARS_KEY] = value } }
            },
            label = { Text(stringResource(R.string.custom_chars)) },
            textStyle = MaterialTheme.typography.body1.copy(fontFamily = fontFamily ?: FontFamily.Default),
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        val setRotate = { checked: Boolean ->
            scope.launch { context.editSettings { it[CUSTOM_ROTATE_KEY] = checked } }
            Unit
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .toggleable(value = rotate, role = Role.Switch, onValueChange = setRotate),
        ) {
            Text(stringResource(R.string.rotate_90), modifier = Modifier.weight(1f))
            Switch(checked = rotate, onCheckedChange = null)
        }
        OutlinedButton(onClick = onChooseFont, modifier = Modifier.padding(top = 4.dp)) {
            Text(stringResource(R.string.choose_font))
        }
    }
}
