package ir.musicplayer.premium.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.musicplayer.premium.R
import ir.musicplayer.premium.data.ScanState
import ir.musicplayer.premium.data.SortOrder
import ir.musicplayer.premium.data.Track
import ir.musicplayer.premium.ui.LibraryViewModel
import ir.musicplayer.premium.ui.components.*

@Composable
fun LibraryScreen(
    vm: LibraryViewModel,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    currentId: Long?,
    onPlay: (List<Track>, Int) -> Unit,
    onMore: (Track) -> Unit
) {
    val tracks by vm.sortedTracks.collectAsStateWithLifecycle()
    val order by vm.sortOrder.collectAsStateWithLifecycle()
    val scan by vm.scanState.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.library_title),
            subtitle = stringResource(R.string.tracks_count, tracks.size),
            actions = {
                IconButton(onClick = vm::scan, enabled = hasPermission && scan !is ScanState.Scanning) {
                    Icon(Icons.Rounded.Refresh, stringResource(R.string.scan_again))
                }
            }
        )
        when {
            !hasPermission -> EmptyState(
                Icons.Rounded.LibraryMusic,
                stringResource(R.string.permission_title),
                stringResource(R.string.permission_msg),
                actionLabel = stringResource(R.string.permission_grant),
                onAction = onRequestPermission
            )
            scan is ScanState.Scanning && tracks.isEmpty() -> LoadingState(stringResource(R.string.scanning))
            scan is ScanState.Failed && tracks.isEmpty() -> EmptyState(
                Icons.Rounded.Warning,
                stringResource(R.string.scan_failed),
                stringResource(R.string.empty_library_msg),
                actionLabel = stringResource(R.string.scan_again),
                onAction = vm::scan
            )
            tracks.isEmpty() -> EmptyState(
                Icons.Rounded.MusicNote,
                stringResource(R.string.empty_library_title),
                stringResource(R.string.empty_library_msg),
                actionLabel = stringResource(R.string.scan_again),
                onAction = vm::scan
            )
            else -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val options = listOf(
                        SortOrder.RECENT to R.string.sort_recent,
                        SortOrder.TITLE to R.string.sort_title,
                        SortOrder.ARTIST to R.string.sort_artist,
                        SortOrder.ALBUM to R.string.sort_album
                    )
                    itemsIndexed(options) { _, (o, label) ->
                        SelectChip(stringResource(label), selected = order == o, onClick = { vm.setSortOrder(o) })
                    }
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)) {
                    itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                        TrackRow(
                            track = track,
                            isCurrent = track.id == currentId,
                            onClick = { onPlay(tracks, index) },
                            onMore = { onMore(track) }
                        )
                    }
                }
            }
        }
    }
}
