package ir.musicplayer.premium.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.musicplayer.premium.R
import ir.musicplayer.premium.data.FAVORITES_ID
import ir.musicplayer.premium.data.ScanState
import ir.musicplayer.premium.data.Track
import ir.musicplayer.premium.ui.LibraryViewModel
import ir.musicplayer.premium.ui.components.*
import ir.musicplayer.premium.ui.theme.Brand

@Composable
fun HomeScreen(
    vm: LibraryViewModel,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPlaylist: (Long) -> Unit
) {
    val tracks by vm.tracks.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val added by vm.recentlyAdded.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val scan by vm.scanState.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, stringResource(R.string.settings_title))
                }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(stringResource(R.string.home_welcome), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.home_subtitle), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }

        when {
            !hasPermission -> item {
                EmptyState(
                    Icons.Rounded.LibraryMusic,
                    stringResource(R.string.permission_title),
                    stringResource(R.string.permission_msg),
                    actionLabel = stringResource(R.string.permission_grant),
                    onAction = onRequestPermission
                )
            }
            scan is ScanState.Scanning && tracks.isEmpty() -> item { LoadingState(stringResource(R.string.scanning)) }
            tracks.isEmpty() -> item {
                EmptyState(
                    Icons.Rounded.MusicNote,
                    stringResource(R.string.empty_library_title),
                    stringResource(R.string.empty_library_msg),
                    actionLabel = stringResource(R.string.scan_again),
                    onAction = vm::scan
                )
            }
            else -> {
                item { ShuffleBanner(onClick = { onShufflePlay(tracks) }) }
                if (recent.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.section_recent)) }
                    item { TrackCards(recent, onPlay) }
                }
                if (added.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.section_added)) }
                    item { TrackCards(added, onPlay) }
                }
                if (favorites.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.section_favorites)) }
                    item { TrackCards(favorites, onPlay) }
                }
                item { SectionHeader(stringResource(R.string.section_playlists)) }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            PlaylistTile(
                                stringResource(R.string.favorites_playlist), favorites.size,
                                Icons.Rounded.Favorite, listOf(Color(0xFFEC4899), Color(0xFF8B5CF6))
                            ) { onOpenPlaylist(FAVORITES_ID) }
                        }
                        items(playlists, key = { it.id }) { p ->
                            PlaylistTile(p.name, p.trackCount, Icons.Rounded.QueueMusic, listOf(Brand.Blue, Brand.Violet)) {
                                onOpenPlaylist(p.id)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShuffleBanner(onClick: () -> Unit) {
    Box(
        Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .height(124.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF6D28D9), Color(0xFF8B5CF6))))
            .clickable(onClick = onClick)
            .padding(20.dp)
    ) {
        Icon(
            Icons.Rounded.MusicNote, null,
            Modifier.size(96.dp).align(Alignment.CenterEnd),
            tint = Color.White.copy(alpha = 0.15f)
        )
        Column(Modifier.align(Alignment.CenterStart)) {
            Text(stringResource(R.string.home_banner_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
            Text(stringResource(R.string.home_banner_subtitle), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Shuffle, null, tint = Color(0xFF4C1D95))
            }
        }
    }
}

@Composable
private fun TrackCards(tracks: List<Track>, onPlay: (List<Track>, Int) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
            Column(Modifier.width(128.dp).clip(RoundedCornerShape(16.dp)).clickable { onPlay(tracks, index) }) {
                Artwork(track.id, Modifier.size(128.dp), shape = RoundedCornerShape(16.dp))
                Spacer(Modifier.height(8.dp))
                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Text(
                    track.displayArtist(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PlaylistTile(
    name: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    colors: List<Color>,
    onClick: () -> Unit
) {
    Column(
        Modifier
            .width(104.dp)
            .height(112.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(colors))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(icon, null, tint = Color.White)
        Column {
            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.tracks_count, count), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
        }
    }
}
