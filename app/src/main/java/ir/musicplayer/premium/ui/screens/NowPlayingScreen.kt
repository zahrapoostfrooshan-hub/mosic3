package ir.musicplayer.premium.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.musicplayer.premium.R
import ir.musicplayer.premium.audio.AudioEffectsHub
import ir.musicplayer.premium.data.VisualizerStyle
import ir.musicplayer.premium.playback.PlayerUiState
import ir.musicplayer.premium.playback.RepeatMode as AppRepeatMode
import ir.musicplayer.premium.ui.components.AppBackground
import ir.musicplayer.premium.ui.components.Artwork
import ir.musicplayer.premium.ui.components.AudioVisualizer
import ir.musicplayer.premium.ui.components.GradientPlayButton
import ir.musicplayer.premium.ui.components.consumeTouches
import ir.musicplayer.premium.ui.theme.Brand
import ir.musicplayer.premium.util.Formatters
import kotlinx.coroutines.flow.StateFlow

@Composable
fun NowPlayingScreen(
    state: PlayerUiState,
    position: StateFlow<Long>,
    isFavorite: Boolean,
    canAddToPlaylist: Boolean,
    animationsEnabled: Boolean,
    visualizerStyle: VisualizerStyle,
    hub: AudioEffectsHub,
    hasVisualizerPermission: Boolean,
    onRequestVisualizerPermission: () -> Unit,
    onClose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val cs = MaterialTheme.colorScheme

    AppBackground(Modifier.fillMaxSize().consumeTouches()) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.close)) }
                Text(
                    stringResource(R.string.now_playing),
                    Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(48.dp))
            }

            BigArtwork(state, animationsEnabled)

            // Title, artist, album, favorite
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(state.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        state.artist.ifBlank { stringResource(R.string.unknown_artist) },
                        color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    if (state.album.isNotBlank()) {
                        Text(
                            state.album, style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                FavoriteButton(isFavorite, onToggleFavorite)
            }

            AudioVisualizer(
                hub = hub,
                style = visualizerStyle,
                isPlaying = state.isPlaying,
                hasPermission = hasVisualizerPermission,
                animationsEnabled = animationsEnabled,
                onRequestPermission = onRequestVisualizerPermission,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp)
            )

            SeekBar(state.durationMs, position, onSeek)

            // Transport controls keep the same left-to-right order in every language.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onShuffle) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            stringResource(if (state.shuffle) R.string.shuffle_on else R.string.shuffle_off),
                            tint = if (state.shuffle) cs.primary else cs.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.previous), Modifier.size(36.dp))
                    }
                    GradientPlayButton(state.isPlaying, onToggle, size = 72.dp)
                    IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Rounded.SkipNext, stringResource(R.string.next), Modifier.size(36.dp))
                    }
                    IconButton(onClick = onRepeat) {
                        Icon(
                            if (state.repeat == AppRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            stringResource(
                                when (state.repeat) {
                                    AppRepeatMode.OFF -> R.string.repeat_off
                                    AppRepeatMode.ALL -> R.string.repeat_all
                                    AppRepeatMode.ONE -> R.string.repeat_one
                                }
                            ),
                            tint = if (state.repeat != AppRepeatMode.OFF) cs.primary else cs.onSurfaceVariant
                        )
                    }
                }
            }

            // Secondary actions: queue, equalizer, add to playlist
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ActionPill(Icons.Rounded.QueueMusic, stringResource(R.string.queue_title), stringResource(R.string.queue_open), onOpenQueue)
                ActionPill(Icons.Rounded.GraphicEq, stringResource(R.string.eq_title), stringResource(R.string.eq_open), onOpenEqualizer)
                ActionPill(
                    Icons.Rounded.PlaylistAdd, stringResource(R.string.menu_add_playlist),
                    stringResource(R.string.menu_add_playlist), onAddToPlaylist, enabled = canAddToPlaylist
                )
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val cs = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = cs.surface, contentColor = cs.onSurface)
    ) {
        Icon(icon, description, Modifier.size(20.dp), tint = cs.primary)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun FavoriteButton(isFavorite: Boolean, onClick: () -> Unit) {
    val scale = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(isFavorite) {
        if (first) {
            first = false
        } else {
            scale.animateTo(1.35f, tween(110))
            scale.animateTo(1f, spring(dampingRatio = 0.45f))
        }
    }
    val tint by animateColorAsState(
        if (isFavorite) Color(0xFFEC4899) else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(200), label = "favTint"
    )
    IconButton(onClick = onClick) {
        Icon(
            if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
            Modifier.scale(scale.value),
            tint = tint
        )
    }
}

@Composable
private fun BigArtwork(state: PlayerUiState, animationsEnabled: Boolean) {
    val scale by animateFloatAsState(
        if (state.isPlaying || !animationsEnabled) 1f else 0.9f,
        if (animationsEnabled) spring(stiffness = 200f) else tween(0), label = "artScale"
    )
    val glow = if (animationsEnabled) {
        val pulse = rememberInfiniteTransition(label = "glow")
        pulse.animateFloat(
            initialValue = 0.25f, targetValue = 0.55f,
            animationSpec = infiniteRepeatable(tween(2000), RepeatMode.Reverse), label = "glowAlpha"
        ).value
    } else 0.3f
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .widthIn(max = 300.dp)
                .aspectRatio(1f)
                .drawBehind {
                    val a = if (state.isPlaying) glow else 0.2f
                    drawCircle(
                        Brush.radialGradient(listOf(Brand.Violet.copy(alpha = a), Brand.Blue.copy(alpha = a / 2), Color.Transparent)),
                        radius = size.minDimension * 0.85f
                    )
                }
                .scale(scale)
                .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = Brand.Blue, spotColor = Brand.Violet)
        ) {
            // Cross-fades when the track changes; falls back to the branded gradient when there is no artwork.
            AnimatedContent(
                targetState = state.currentId,
                transitionSpec = {
                    (fadeIn(tween(350)) + scaleIn(initialScale = 0.94f, animationSpec = tween(350))) togetherWith fadeOut(tween(200))
                },
                label = "artwork"
            ) { id ->
                Artwork(id, Modifier.fillMaxSize(), shape = RoundedCornerShape(28.dp), sizePx = 768)
            }
        }
    }
}

@Composable
private fun SeekBar(durationMs: Long, position: StateFlow<Long>, onSeek: (Long) -> Unit) {
    val pos by position.collectAsState()
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = durationMs.coerceAtLeast(0L)
    val fraction = dragging ?: if (duration > 0) (pos.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val shownMs = (fraction * duration).toLong()
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        // The slider always runs left to right, like the transport controls.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Slider(
                value = fraction,
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    dragging?.let { onSeek((it * duration).toLong()) }
                    dragging = null
                },
                enabled = duration > 0,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = cs.primary,
                    inactiveTrackColor = cs.outline
                )
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(Formatters.duration(shownMs), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Text(Formatters.duration(duration), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            }
        }
    }
}
