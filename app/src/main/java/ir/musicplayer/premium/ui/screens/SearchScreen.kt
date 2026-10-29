package ir.musicplayer.premium.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.musicplayer.premium.R
import ir.musicplayer.premium.data.Track
import ir.musicplayer.premium.data.TrackGroup
import ir.musicplayer.premium.ui.LibraryViewModel
import ir.musicplayer.premium.ui.components.*

@Composable
fun SearchScreen(
    vm: LibraryViewModel,
    currentId: Long?,
    onPlay: (List<Track>, Int) -> Unit,
    onMore: (Track) -> Unit
) {
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.searchResults.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.nav_search))
        OutlinedTextField(
            value = query,
            onValueChange = vm::setQuery,
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { vm.setQuery("") }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear)) }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = cs.primary,
                unfocusedBorderColor = cs.outline,
                focusedContainerColor = cs.surface,
                unfocusedContainerColor = cs.surface
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        )
        when {
            results.isBlankQuery -> EmptyState(
                Icons.Rounded.Search,
                stringResource(R.string.search_idle_title),
                stringResource(R.string.search_idle_msg)
            )
            results.isEmpty -> EmptyState(
                Icons.Rounded.Search,
                stringResource(R.string.search_empty_title),
                stringResource(R.string.search_empty_msg)
            )
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                if (results.tracks.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.search_songs)) }
                    itemsIndexed(results.tracks, key = { _, t -> "t${t.id}" }) { index, track ->
                        TrackRow(track, track.id == currentId, onClick = { onPlay(results.tracks, index) }, onMore = { onMore(track) })
                    }
                }
                if (results.artists.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.search_artists)) }
                    items(results.artists, key = { "a${it.name}" }) { g -> GroupRow(g) { onPlay(g.tracks, 0) } }
                }
                if (results.albums.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.search_albums)) }
                    items(results.albums, key = { "b${it.name}" }) { g -> GroupRow(g) { onPlay(g.tracks, 0) } }
                }
            }
        }
    }
}

@Composable
private fun GroupRow(group: TrackGroup, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(group.tracks.firstOrNull()?.id, Modifier.size(52.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.tracks_count, group.tracks.size),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.Rounded.PlayArrow, stringResource(R.string.play), tint = MaterialTheme.colorScheme.primary)
    }
}
