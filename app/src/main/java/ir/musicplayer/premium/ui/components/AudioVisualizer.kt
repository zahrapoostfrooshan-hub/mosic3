package ir.musicplayer.premium.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import ir.musicplayer.premium.R
import ir.musicplayer.premium.audio.AudioEffectsHub
import ir.musicplayer.premium.audio.SpectrumMath
import ir.musicplayer.premium.data.VisualizerStyle
import ir.musicplayer.premium.ui.theme.Brand
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val BAR_COUNT = 32

private enum class VizMode { REAL, DECORATIVE }

/**
 * Real FFT spectrum from the player's audio session when possible; otherwise a clearly labelled
 * decorative animation. Work only happens while the screen is STARTED and the music is playing.
 */
@Composable
fun AudioVisualizer(
    hub: AudioEffectsHub,
    style: VisualizerStyle,
    isPlaying: Boolean,
    hasPermission: Boolean,
    animationsEnabled: Boolean,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (style == VisualizerStyle.OFF) return

    var bars by remember { mutableStateOf(FloatArray(BAR_COUNT)) }
    var mode by remember { mutableStateOf(VizMode.DECORATIVE) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(style, isPlaying, hasPermission, animationsEnabled) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!isPlaying) {
                bars = FloatArray(BAR_COUNT)
                return@repeatOnLifecycle
            }
            val real = hasPermission && hub.acquireVisualizer()
            mode = if (real) VizMode.REAL else VizMode.DECORATIVE
            try {
                val buffer = ByteArray(if (real) hub.fftSize().coerceAtLeast(64) else 0)
                val start = System.nanoTime()
                while (isActive) {
                    if (real) {
                        if (hub.readFft(buffer)) bars = SpectrumMath.toBars(buffer, BAR_COUNT, bars)
                    } else if (animationsEnabled) {
                        val t = (System.nanoTime() - start) / 1_000_000_000f
                        bars = FloatArray(BAR_COUNT) { i ->
                            (0.30f + 0.22f * sin(t * 2.2f + i * 0.55f) + 0.12f * sin(t * 3.7f + i * 1.3f)).coerceIn(0.05f, 1f)
                        }
                    } else {
                        bars = FloatArray(BAR_COUNT) { 0.12f }
                    }
                    delay(if (real) 33L else 50L)
                }
            } finally {
                if (real) hub.releaseVisualizer()
            }
        }
    }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val height = if (style == VisualizerStyle.CIRCLE) 150.dp else 72.dp
        val violet = Brand.Violet
        val blue = Brand.Blue
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val values = bars // read inside draw: only redraws, no recomposition per frame
            val n = values.size
            if (style == VisualizerStyle.BARS) {
                val gap = 4.dp.toPx()
                val barWidth = (size.width - gap * (n - 1)) / n
                for (i in 0 until n) {
                    val h = (values[i] * size.height).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(violet, blue), startY = size.height - h, endY = size.height),
                        topLeft = Offset(i * (barWidth + gap), size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(barWidth / 2f)
                    )
                }
            } else {
                val center = Offset(size.width / 2f, size.height / 2f)
                val inner = size.minDimension * 0.28f
                val maxLen = size.minDimension * 0.22f
                for (i in 0 until n) {
                    val angle = (2.0 * PI * i / n) - PI / 2
                    val len = 3.dp.toPx() + values[i] * maxLen
                    val dx = cos(angle).toFloat()
                    val dy = sin(angle).toFloat()
                    drawLine(
                        brush = Brush.linearGradient(listOf(blue, violet)),
                        start = Offset(center.x + dx * inner, center.y + dy * inner),
                        end = Offset(center.x + dx * (inner + len), center.y + dy * (inner + len)),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        // Be honest about what is shown.
        val cs = MaterialTheme.colorScheme
        if (isPlaying) {
            when {
                mode == VizMode.REAL -> Text(
                    stringResource(R.string.viz_live), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant
                )
                !hasPermission -> {
                    Text(
                        stringResource(R.string.viz_decorative), style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant, textAlign = TextAlign.Center
                    )
                    Text(
                        stringResource(R.string.viz_enable_real),
                        Modifier.clickable(onClick = onRequestPermission).padding(vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium, color = cs.primary
                    )
                    Text(
                        stringResource(R.string.viz_permission_note), style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant, textAlign = TextAlign.Center
                    )
                }
                else -> Text(
                    stringResource(R.string.viz_unavailable), style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant, textAlign = TextAlign.Center
                )
            }
        }
    }
}
