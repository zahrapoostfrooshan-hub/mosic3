package ir.musicplayer.premium.ui.components

import android.graphics.Bitmap
import android.content.Context
import android.util.LruCache
import android.util.Size
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.musicplayer.premium.R
import ir.musicplayer.premium.data.Track
import ir.musicplayer.premium.playback.PlayerUiState
import ir.musicplayer.premium.ui.theme.Brand
import ir.musicplayer.premium.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------- background & helpers

@Composable
fun AppBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier
            .background(Brush.verticalGradient(listOf(cs.surfaceVariant, cs.background, cs.background)))
            .drawBehind {
                val center = Offset(size.width * 0.9f, 0f)
                val radius = size.width * 0.8f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Brand.Violet.copy(alpha = 0.22f), Color.Transparent),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            },
        content = content
    )
}

/** Stops taps from reaching screens drawn underneath an overlay. */
fun Modifier.consumeTouches(): Modifier = pointerInput(Unit) { detectTapGestures { } }

@Composable
fun Track.displayArtist(): String = artist.ifBlank { stringResource(R.string.unknown_artist) }

@Composable
fun Track.displayAlbum(): String = album.ifBlank { stringResource(R.string.unknown_album) }

// ---------------------------------------------------------------- artwork

object ArtworkLoader {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val misses = HashSet<String>()

    suspend fun load(context: Context, trackId: Long, size: Int): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$trackId:$size"
        cache.get(key)?.let { return@withContext it }
        if (synchronized(misses) { key in misses }) return@withContext null
        try {
            val uri = android.content.ContentUris.withAppendedId(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, trackId
            )
            val bmp = context.contentResolver.loadThumbnail(uri, Size(size, size), null)
            cache.put(key, bmp)
            bmp
        } catch (e: Exception) {
            synchronized(misses) { misses.add(key) }
            null
        }
    }
}

private val placeholderPalettes = listOf(
    listOf(Color(0xFF3D7BFF), Color(0xFF8B5CF6)),
    listOf(Color(0xFF0EA5E9), Color(0xFF6366F1)),
    listOf(Color(0xFFEC4899), Color(0xFF8B5CF6)),
    listOf(Color(0xFF14B8A6), Color(0xFF3B82F6))
)

@Composable
fun Artwork(
    trackId: Long?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    sizePx: Int = 256
) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, trackId) {
        value = if (trackId == null) null else ArtworkLoader.load(context, trackId, sizePx)
    }
    val palette = placeholderPalettes[((trackId ?: 0L).mod(placeholderPalettes.size.toLong())).toInt()]
    Box(
        modifier.clip(shape).background(Brush.linearGradient(palette)),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.fillMaxSize(0.5f))
        }
    }
}

// ---------------------------------------------------------------- headers & states

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        actions()
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(96.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Brand.Violet.copy(alpha = 0.35f), Brand.Blue.copy(alpha = 0.10f)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun LoadingState(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------- rows, chips, buttons

@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isCurrent) cs.primary.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(track.id, Modifier.size(52.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold,
                color = if (isCurrent) cs.primary else cs.onSurface
            )
            Text(
                track.displayArtist(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
            )
        }
        Text(Formatters.duration(track.durationMs), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        IconButton(onClick = onMore) {
            Icon(Icons.Rounded.MoreVert, stringResource(R.string.more_options), tint = cs.onSurfaceVariant)
        }
    }
}

@Composable
fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .then(if (selected) Modifier.background(Brand.accent) else Modifier.background(cs.surfaceVariant))
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else cs.onSurfaceVariant
        )
    }
}

@Composable
fun GradientPlayButton(isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 72.dp) {
    val description = stringResource(if (isPlaying) R.string.pause else R.string.play)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(stiffness = 600f), label = "playPress")
    Box(
        modifier
            .size(size)
            .scale(pressScale)
            .shadow(20.dp, CircleShape, ambientColor = Brand.Blue, spotColor = Brand.Blue)
            .clip(CircleShape)
            .background(Brand.accent)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isPlaying,
            transitionSpec = { (fadeIn(tween(160)) + scaleIn(initialScale = 0.7f, animationSpec = tween(160))) togetherWith fadeOut(tween(100)) },
            label = "playIcon"
        ) { playing ->
            Icon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                null,
                Modifier.size(size * 0.5f),
                tint = Color.White
            )
        }
    }
}

/** "45 min" / "2 h 5 min" in the current language. */
@Composable
fun totalDurationText(ms: Long): String {
    val (h, m) = Formatters.hoursMinutes(ms)
    return if (h > 0) stringResource(R.string.duration_hm, h, m) else stringResource(R.string.duration_min, m)
}

// ---------------------------------------------------------------- mini player

@Composable
fun MiniPlayer(
    state: PlayerUiState,
    position: StateFlow<Long>,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val pos by position.collectAsState()
    val progress = if (state.durationMs > 0) (pos.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    val openLabel = stringResource(R.string.mini_player_open)
    Surface(
        modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(22.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.6f))
    ) {
        Column {
            Row(
                Modifier
                    .clickable(onClickLabel = openLabel, onClick = onOpen)
                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Artwork(state.currentId, Modifier.size(44.dp), shape = RoundedCornerShape(12.dp), sizePx = 128)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(
                        state.artist.ifBlank { stringResource(R.string.unknown_artist) },
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                    )
                }
                // Transport controls keep the same left-to-right order in every language.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onPrevious) { Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.previous)) }
                        GradientPlayButton(state.isPlaying, onToggle, size = 40.dp)
                        IconButton(onClick = onNext) { Icon(Icons.Rounded.SkipNext, stringResource(R.string.next)) }
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = cs.primary,
                trackColor = Color.Transparent
            )
        }
    }
}
