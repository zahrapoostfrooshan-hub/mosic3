package ir.musicplayer.premium.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.musicplayer.premium.R
import ir.musicplayer.premium.audio.AudioEffectsHub
import ir.musicplayer.premium.audio.EffectsState
import ir.musicplayer.premium.audio.EqLogic
import ir.musicplayer.premium.data.EffectSettings
import ir.musicplayer.premium.data.EqPreset
import ir.musicplayer.premium.data.Prefs
import ir.musicplayer.premium.ui.components.*

private fun presetLabel(preset: EqPreset): Int = when (preset) {
    EqPreset.NORMAL -> R.string.preset_normal
    EqPreset.BASS_BOOST -> R.string.preset_bass_boost
    EqPreset.TREBLE_BOOST -> R.string.preset_treble_boost
    EqPreset.VOCAL -> R.string.preset_vocal
    EqPreset.CLASSICAL -> R.string.preset_classical
    EqPreset.ROCK -> R.string.preset_rock
    EqPreset.POP -> R.string.preset_pop
    EqPreset.CUSTOM -> R.string.preset_custom
}

@Composable
fun EqualizerScreen(hub: AudioEffectsHub, prefs: Prefs, onBack: () -> Unit) {
    val fx by hub.state.collectAsStateWithLifecycle()
    val settings by prefs.effects.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme

    AppBackground(Modifier.fillMaxSize().consumeTouches()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            ScreenHeader(
                title = stringResource(R.string.eq_title),
                onBack = onBack,
                actions = {
                    TextButton(onClick = hub::resetEqualizer, enabled = fx.eqSupported) {
                        Text(stringResource(R.string.eq_reset))
                    }
                }
            )
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EqualizerCard(hub, fx, settings)
                BassCard(hub, fx, settings)
                Text(
                    stringResource(R.string.eq_device_note),
                    Modifier.padding(horizontal = 8.dp),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun EqualizerCard(hub: AudioEffectsHub, fx: EffectsState, settings: EffectSettings) {
    val cs = MaterialTheme.colorScheme
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.GraphicEq, null, tint = cs.primary)
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.eq_enable), Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
            )
            Switch(
                checked = settings.eqEnabled && fx.eqSupported,
                onCheckedChange = { hub.setEqEnabled(it) },
                enabled = fx.eqSupported
            )
        }
        when {
            !fx.attached -> Note(stringResource(R.string.eq_not_ready))
            !fx.eqSupported -> {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.eq_unsupported_title), fontWeight = FontWeight.SemiBold)
                Note(stringResource(R.string.eq_unsupported_msg))
            }
            else -> {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.eq_presets), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                if (fx.bandCentersMilliHz.size >= EqLogic.MIN_BANDS_FOR_PRESETS) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(EqPreset.selectable) { p ->
                            SelectChip(stringResource(presetLabel(p)), settings.preset == p, { hub.applyPreset(p) })
                        }
                        if (settings.preset == EqPreset.CUSTOM) {
                            item { SelectChip(stringResource(R.string.preset_custom), true, {}) }
                        }
                    }
                } else {
                    Note(stringResource(R.string.eq_presets_unavailable))
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.eq_bands), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                // Sliders always run low -> high from left to right, in both languages.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    fx.bandCentersMilliHz.forEachIndexed { index, centre ->
                        BandRow(
                            centreMilliHz = centre,
                            levelMb = fx.levelsMb.getOrElse(index) { 0 },
                            minMb = fx.minLevelMb,
                            maxMb = fx.maxLevelMb,
                            enabled = settings.eqEnabled,
                            onChange = { hub.setBandLevel(index, it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BandRow(centreMilliHz: Int, levelMb: Int, minMb: Int, maxMb: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    val (number, kilo) = EqLogic.frequencyLabel(centreMilliHz)
    val label = stringResource(if (kilo) R.string.freq_khz else R.string.freq_hz, number)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(84.dp), style = MaterialTheme.typography.labelMedium)
        Slider(
            value = levelMb.toFloat().coerceIn(minMb.toFloat(), maxMb.toFloat()),
            onValueChange = { onChange(it.toInt()) },
            valueRange = minMb.toFloat()..maxMb.toFloat().coerceAtLeast(minMb + 1f),
            enabled = enabled,
            modifier = Modifier.weight(1f)
        )
        Text(
            stringResource(R.string.db_value, EqLogic.decibelText(levelMb)),
            Modifier.width(76.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BassCard(hub: AudioEffectsHub, fx: EffectsState, settings: EffectSettings) {
    val cs = MaterialTheme.colorScheme
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.GraphicEq, null, tint = cs.primary)
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.bass_enable), Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
            )
            Switch(
                checked = settings.bassEnabled && fx.bassSupported,
                onCheckedChange = { hub.setBassEnabled(it) },
                enabled = fx.bassSupported
            )
        }
        when {
            !fx.attached -> Note(stringResource(R.string.eq_not_ready))
            !fx.bassSupported -> Note(stringResource(R.string.bass_unsupported))
            !fx.bassStrengthSupported -> Note(stringResource(R.string.bass_fixed))
            else -> {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.bass_strength), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Slider(
                            value = settings.bassStrength.toFloat(),
                            onValueChange = { hub.setBassStrength(it.toInt()) },
                            valueRange = 0f..1000f,
                            enabled = settings.bassEnabled,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            stringResource(R.string.percent_value, settings.bassStrength / 10),
                            Modifier.width(56.dp), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text, Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
