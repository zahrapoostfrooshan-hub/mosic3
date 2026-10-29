package ir.musicplayer.premium.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.musicplayer.premium.R
import ir.musicplayer.premium.data.AppLanguage
import ir.musicplayer.premium.data.Prefs
import ir.musicplayer.premium.data.ScanState
import ir.musicplayer.premium.data.ThemeMode
import ir.musicplayer.premium.data.VisualizerStyle
import ir.musicplayer.premium.ui.components.AppBackground
import ir.musicplayer.premium.ui.components.ScreenHeader
import ir.musicplayer.premium.ui.components.SelectChip
import ir.musicplayer.premium.ui.components.consumeTouches

@Composable
fun SettingsScreen(
    prefs: Prefs,
    scanState: ScanState,
    hasPermission: Boolean,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit
) {
    val theme by prefs.theme.collectAsStateWithLifecycle()
    val minSec by prefs.minDurationSec.collectAsStateWithLifecycle()
    val noisy by prefs.pauseOnNoisy.collectAsStateWithLifecycle()
    val fx by prefs.effects.collectAsStateWithLifecycle()
    val language = prefs.language
    val context = LocalContext.current
    val version = remember(context) {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
    }

    AppBackground(Modifier.fillMaxSize().consumeTouches()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            ScreenHeader(stringResource(R.string.settings_title), onBack = onBack)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsCard(Icons.Rounded.Language, stringResource(R.string.settings_language)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip(stringResource(R.string.language_fa), language == AppLanguage.FA, {
                            if (language != AppLanguage.FA) {
                                prefs.setLanguage(AppLanguage.FA)
                                onLanguageChanged(AppLanguage.FA)
                            }
                        })
                        SelectChip(stringResource(R.string.language_en), language == AppLanguage.EN, {
                            if (language != AppLanguage.EN) {
                                prefs.setLanguage(AppLanguage.EN)
                                onLanguageChanged(AppLanguage.EN)
                            }
                        })
                    }
                }
                SettingsCard(Icons.Rounded.DarkMode, stringResource(R.string.settings_theme)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip(stringResource(R.string.theme_dark), theme == ThemeMode.DARK, { prefs.setTheme(ThemeMode.DARK) })
                        SelectChip(stringResource(R.string.theme_light), theme == ThemeMode.LIGHT, { prefs.setTheme(ThemeMode.LIGHT) })
                        SelectChip(stringResource(R.string.theme_system), theme == ThemeMode.SYSTEM, { prefs.setTheme(ThemeMode.SYSTEM) })
                    }
                }
                SettingsCard(Icons.Rounded.GraphicEq, stringResource(R.string.settings_audio)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.pause_on_unplug), fontWeight = FontWeight.SemiBold)
                            Text(
                                stringResource(R.string.pause_on_unplug_desc),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = noisy, onCheckedChange = { prefs.setPauseOnNoisy(it) })
                    }
                }
                SettingsCard(Icons.Rounded.GraphicEq, stringResource(R.string.eq_title)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.eq_settings_desc), Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onOpenEqualizer) { Text(stringResource(R.string.eq_open)) }
                    }
                }
                SettingsCard(Icons.Rounded.Palette, stringResource(R.string.settings_visual)) {
                    Text(stringResource(R.string.viz_title), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VisualizerStyle.values().toList()) { style ->
                            val label = when (style) {
                                VisualizerStyle.BARS -> R.string.viz_bars
                                VisualizerStyle.CIRCLE -> R.string.viz_circle
                                VisualizerStyle.OFF -> R.string.viz_off
                            }
                            SelectChip(
                                stringResource(label), fx.visualizerStyle == style,
                                { prefs.updateEffects { it.copy(visualizerStyle = style) } }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.anim_title), fontWeight = FontWeight.SemiBold)
                            Text(
                                stringResource(R.string.anim_desc),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = fx.animationsEnabled,
                            onCheckedChange = { on -> prefs.updateEffects { it.copy(animationsEnabled = on) } }
                        )
                    }
                }
                SettingsCard(Icons.Rounded.Folder, stringResource(R.string.settings_library)) {
                    Text(stringResource(R.string.skip_short), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val options = listOf(0, 30, 60)
                        items(options.size) { i ->
                            val sec = options[i]
                            SelectChip(
                                if (sec == 0) stringResource(R.string.short_off) else stringResource(R.string.seconds_value, sec),
                                minSec == sec,
                                { prefs.setMinDurationSec(sec) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = onScan, enabled = hasPermission && scanState !is ScanState.Scanning) {
                            Icon(Icons.Rounded.Refresh, null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.scan_again))
                        }
                        Spacer(Modifier.width(12.dp))
                        val status = when (scanState) {
                            is ScanState.Scanning -> stringResource(R.string.scanning)
                            is ScanState.Done -> stringResource(R.string.scan_result, scanState.count)
                            is ScanState.Failed -> stringResource(R.string.scan_failed)
                            else -> ""
                        }
                        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                SettingsCard(Icons.Rounded.Info, stringResource(R.string.settings_about)) {
                    Text(stringResource(R.string.app_name), fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.about_version, version), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.about_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsCard(icon: ImageVector, title: String, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(22.dp), color = cs.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = cs.primary)
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
