package com.zerokoo.gallery.tuning

import android.content.ClipData
import android.content.ClipboardManager
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.glass.GlassStyle
import com.zerokoo.gallery.core.ui.glass.GlassTier
import java.util.Locale

private class Knob(
    @param:StringRes val label: Int,
    val range: ClosedFloatingPointRange<Float>,
    val read: (GlassStyle) -> Float,
    val write: (GlassStyle, Float) -> GlassStyle,
)

private val Knobs =
    listOf(
        Knob(R.string.glass_refraction, 0f..60f, { it.refraction.value }) { style, value -> style.copy(refraction = value.dp) },
        Knob(R.string.glass_bezel, 1f..40f, { it.bezel.value }) { style, value -> style.copy(bezel = value.dp) },
        Knob(R.string.glass_blur, 0f..30f, { it.blur.value }) { style, value -> style.copy(blur = value.dp) },
        Knob(R.string.glass_saturation, 0f..2.5f, { it.saturation }) { style, value -> style.copy(saturation = value) },
        Knob(R.string.glass_tint, 0f..1f, { it.tint.alpha }) { style, value -> style.copy(tint = style.tint.copy(alpha = value)) },
        Knob(R.string.glass_darkest, 0f..1f, { it.darkest }) { style, value -> style.copy(darkest = value.coerceAtMost(style.brightest)) },
        Knob(R.string.glass_brightest, 0f..1f, { it.brightest }) { style, value ->
            style.copy(brightest = value.coerceAtLeast(style.darkest))
        },
        Knob(R.string.glass_rim, 0f..1f, { it.rim }) { style, value -> style.copy(rim = value) },
        Knob(R.string.glass_glow, 0f..1f, { it.glow }) { style, value -> style.copy(glow = value) },
    )

private val GlassTier.label: Int
    @StringRes get() =
        when (this) {
            GlassTier.Solid -> R.string.glass_solid
            GlassTier.Translucent -> R.string.glass_translucent
            GlassTier.Blurred -> R.string.glass_blurred
            GlassTier.Refracting -> R.string.glass_refracting
        }

/** [tier] 가 null 이면 기기를 따른다. */
@Composable
fun GlassControls(
    style: GlassStyle,
    tier: GlassTier?,
    onStyle: (GlassStyle) -> Unit,
    onTier: (GlassTier?) -> Unit,
    onReset: () -> Unit,
    onSwitchTheme: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        Column(Modifier.align(Alignment.TopEnd).widthIn(max = 360.dp), horizontalAlignment = Alignment.End) {
            Button(onClick = { open = !open }) { Text(stringResource(R.string.glass_controls)) }
            if (open) {
                Surface(shape = MaterialTheme.shapes.large) {
                    Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()).padding(16.dp)) {
                        Knobs.forEach { knob ->
                            val value = knob.read(style)
                            Text(
                                stringResource(knob.label, String.format(Locale.ROOT, "%.2f", value)),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Slider(value, { onStyle(knob.write(style, it)) }, valueRange = knob.range, modifier = Modifier.fillMaxWidth())
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassTier.entries.forEach { choice ->
                                FilterChip(
                                    selected = choice == tier,
                                    onClick = { onTier(if (choice == tier) null else choice) },
                                    label = { Text(stringResource(choice.label)) },
                                )
                            }
                        }
                        Actions(style, onReset, onSwitchTheme)
                    }
                }
            }
        }
    }
}

@Composable
private fun Actions(
    style: GlassStyle,
    onReset: () -> Unit,
    onSwitchTheme: () -> Unit,
) {
    val context = LocalContext.current
    FlowRow {
        TextButton(onSwitchTheme) { Text(stringResource(R.string.glass_theme)) }
        TextButton(onReset) { Text(stringResource(R.string.glass_reset)) }
        TextButton(onClick = {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("GlassStyle", style.toString()))
        }) { Text(stringResource(R.string.glass_copy)) }
    }
}
