package ir.musicplayer.premium.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import ir.musicplayer.premium.data.ThemeMode

object Brand {
    val Navy0 = Color(0xFF050816)
    val Navy1 = Color(0xFF0A1030)
    val Navy2 = Color(0xFF111A40)
    val Blue = Color(0xFF3D7BFF)
    val Violet = Color(0xFF8B5CF6)
    val accent: Brush = Brush.linearGradient(listOf(Blue, Violet))
}

private val DarkScheme = darkColorScheme(
    primary = Brand.Blue,
    onPrimary = Color.White,
    secondary = Brand.Violet,
    onSecondary = Color.White,
    background = Brand.Navy0,
    onBackground = Color(0xFFEAF0FF),
    surface = Brand.Navy1,
    onSurface = Color(0xFFEAF0FF),
    surfaceVariant = Brand.Navy2,
    onSurfaceVariant = Color(0xFF9AA8D6),
    outline = Color(0xFF2A3566),
    primaryContainer = Color(0xFF1B2A6B)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF2F6BFF),
    onPrimary = Color.White,
    secondary = Color(0xFF7C4DFF),
    background = Color(0xFFF3F6FF),
    onBackground = Color(0xFF0B1230),
    surface = Color.White,
    onSurface = Color(0xFF0B1230),
    surfaceVariant = Color(0xFFE6ECFF),
    onSurfaceVariant = Color(0xFF5A678F),
    outline = Color(0xFFC3CDF0)
)

@Composable
fun MusicTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
}
