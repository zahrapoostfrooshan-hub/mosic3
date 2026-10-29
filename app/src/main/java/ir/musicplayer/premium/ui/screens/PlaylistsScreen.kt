package ir.musicplayer.premium.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.musicplayer.premium.R
import ir.musicplayer.premium.data.ListSort
import ir.musicplayer.premium.data.PlaylistSummary
import ir.musicplayer.premium.data.Track
import ir.musicplayer.premium.data.TrackQueries
import ir.musicplayer.premium.ui.components.*
import ir.musicplayer.premium.ui.theme.Brand

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistSummary>,
    durations: Map<Long, Long>,
    favoritesCount: Int,
    favoritesDurationMs: Long,
    onOpen: (Long) -> Unit,
    onCreate: () -> Unit,
    onRename: (PlaylistSummary) -> Unit,
    onDelete: (PlaylistSummary) -> Unit,
    favoritesId: Long
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            stringResource(R.string.playlists_title),
            actions = {
                IconButton(onClick = onCreate) { Icon(Icons.Rounded.Add, stringResource(R.string.playlist_new)) }
            }
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                PlaylistRow(
                    stringResource(R.string.favorites_playlist), favoritesCount, favoritesDurationMs,
                    Icons.Rounded.Favorite, listOf(Color(0xFFEC4899), Color(0xFF8B5CF6)),
                    onClick = { onOpen(favoritesId) }, onRename = null, onDelete = null
                )
            }
            if (playlists.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Rounded.QueueMusic,
                        stringResource(R.string.playlists_empty_title),
                        stringResource(R.string.playlists_empty_msg),
                        actionLabel = stringResource(R.string.playlist_new),
                        onAction = onCreate
                    )
                }
            } else {
                items(playlists, key = { it.id }) { p ->
                    PlaylistRow(
                        p.name, p.trackCount, durations[p.id] ?: 0L, Icons.Rounded.QueueMusic, listOf(Brand.Blue, Brand.Violet),
                        onClick = { onOpen(p.id) }, onRename = { onRename(p) }, onDelete = { onDelete(p) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistRow(
    name: String,
    count: Int,
    durationMs: Long,
    icon: ImageVector,
    colors: List<Color>,
    onClick: () -> Unit,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val subtitle = if (durationMs > 0) {
        stringResource(R.string.count_and_duration, stringResource(R.string.tracks_count, count), totalDurationText(durationMs))
    } else stringResource(R.string.tracks_count, count)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(colors)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = Color.White) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onRename != null) {
            IconButton(onClick = onRename) {
                Icon(Icons.Rounded.Edit, stringResource(R.string.playlist_rename), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Shared by playlist detail and the favorites list. */
@Composable
fun TrackListScreen(
    title: String,
    tracks: List<Track>,
    currentId: Long?,
    onBack: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onMore: (Track) -> Unit,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    var sort by rememberSaveable { mutableStateOf(ListSort.ADDED) }
    val sorted = remember(tracks, sort) { TrackQueries.sortList(tracks, sort) }
    val totalMs = remember(tracks) { tracks.sumOf { it.durationMs } }
    val subtitle = stringResource(
        R.string.count_and_duration,
        stringResource(R.string.tracks_count, tracks.size),
        totalDurationText(totalMs)
    )

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title, subtitle = subtitle, onBack = onBack,
            actions = {
                if (onRename != null) {
                    IconButton(onClick = onRename) { Icon(Icons.Rounded.Edit, stringResource(R.string.playlist_rename)) }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
                }
            }
        )
        if (tracks.isEmpty()) {
            EmptyState(
                Icons.Rounded.QueueMusic,
                stringResource(R.string.playlist_empty_title),
                stringResource(R.string.playlist_empty_msg)
            )
        } else {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { onPlay(sorted, 0) }) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.play_all))
                }
                OutlinedButton(onClick = { onShufflePlay(sorted) }) {
                    Icon(Icons.Rounded.Shuffle, null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.shuffle_play))
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options = listOf(
                    ListSort.ADDED to R.string.sort_added,
                    ListSort.TITLE to R.string.sort_title,
                    ListSort.ARTIST to R.string.sort_artist,
                    ListSort.ALBUM to R.string.sort_album,
                    ListSort.DURATION to R.string.sort_duration
                )
                itemsIndexed(options) { _, (option, label) ->
                    SelectChip(stringResource(label), sort == option, { sort = option })
                }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)) {
                itemsIndexed(sorted, key = { _, t -> t.id }) { index, track ->
                    TrackRow(track, track.id == currentId, onClick = { onPlay(sorted, index) }, onMore = { onMore(track) })
                }
            }
        }
    }
}
