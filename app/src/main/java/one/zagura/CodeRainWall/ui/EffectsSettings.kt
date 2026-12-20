package one.zagura.CodeRainWall.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.Divider
import androidx.compose.material.Slider
import androidx.compose.material.Switch
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.launch
import one.zagura.CodeRainWall.ABERRATION_DEFAULT
import one.zagura.CodeRainWall.ABERRATION_KEY
import one.zagura.CodeRainWall.ABERRATION_STRENGTH_DEFAULT
import one.zagura.CodeRainWall.ABERRATION_STRENGTH_KEY
import one.zagura.CodeRainWall.ABERRATION_STRENGTH_RANGE
import one.zagura.CodeRainWall.R
import one.zagura.CodeRainWall.colorSettings

@Composable
fun EffectsSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by remember { context.colorSettings.data }.collectAsState(initial = null)
    val enabled = prefs?.get(ABERRATION_KEY) ?: ABERRATION_DEFAULT
    val savedStrength = prefs?.get(ABERRATION_STRENGTH_KEY) ?: ABERRATION_STRENGTH_DEFAULT

    SectionHeader(stringResource(R.string.effects))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = enabled, role = Role.Switch) { on ->
                scope.launch {
                    context.colorSettings.edit { it[ABERRATION_KEY] = on }
                    context.reloadWallpaper()
                }
            }
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(stringResource(R.string.chromatic_aberration), modifier = Modifier.weight(1f))
        Switch(checked = enabled, onCheckedChange = null)
    }
    if (enabled) {
        // The slider moves freely; the value is saved (and the wallpaper reloaded) on release.
        var strength by remember(savedStrength) { mutableFloatStateOf(savedStrength.toFloat()) }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        ) {
            Text(stringResource(R.string.strength), modifier = Modifier.width(96.dp))
            Slider(
                value = strength,
                onValueChange = { strength = it },
                valueRange = ABERRATION_STRENGTH_RANGE.first.toFloat()..ABERRATION_STRENGTH_RANGE.last.toFloat(),
                steps = ABERRATION_STRENGTH_RANGE.last - ABERRATION_STRENGTH_RANGE.first - 1,
                onValueChangeFinished = {
                    scope.launch {
                        context.colorSettings.edit { it[ABERRATION_STRENGTH_KEY] = strength.toInt() }
                        context.reloadWallpaper()
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
    Divider(color = Color.Black, thickness = 1.dp)
}
