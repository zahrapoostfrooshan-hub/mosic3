package ir.musicplayer.premium.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.musicplayer.premium.MusicApp
import ir.musicplayer.premium.data.FAVORITES_ID
import ir.musicplayer.premium.data.PlaylistSummary
import ir.musicplayer.premium.data.SearchResults
import ir.musicplayer.premium.data.SortOrder
import ir.musicplayer.premium.data.Track
import ir.musicplayer.premium.data.TrackQueries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as MusicApp).repository
    private val keepAlive = SharingStarted.WhileSubscribed(5_000)

    val tracks: StateFlow<List<Track>> = repo.tracks
    val scanState = repo.scanState

    val sortOrder = MutableStateFlow(SortOrder.RECENT)
    val sortedTracks: StateFlow<List<Track>> = combine(tracks, sortOrder) { t, o -> TrackQueries.sort(t, o) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, keepAlive, emptyList())

    val recentlyAdded: StateFlow<List<Track>> = tracks
        .map { t -> t.sortedByDescending { it.dateAddedSec }.take(15) }
        .stateIn(viewModelScope, keepAlive, emptyList())

    val favoriteIds: StateFlow<Set<Long>> = repo.favoriteIds
        .map { it.toSet() }
        .stateIn(viewModelScope, keepAlive, emptySet())

    val favorites: StateFlow<List<Track>> = combine(tracks, repo.favoriteIds) { t, ids -> TrackQueries.resolve(ids, t) }
        .stateIn(viewModelScope, keepAlive, emptyList())

    val recent: StateFlow<List<Track>> = combine(tracks, repo.recentIds) { t, ids -> TrackQueries.resolve(ids, t) }
        .stateIn(viewModelScope, keepAlive, emptyList())

    val playlists: StateFlow<List<PlaylistSummary>> = repo.playlists
        .stateIn(viewModelScope, keepAlive, emptyList())

    /** Total length per playlist id (tracks missing from the library count as zero). */
    val playlistDurations: StateFlow<Map<Long, Long>> = combine(tracks, repo.allPlaylistEntries) { t, entries ->
        val duration = t.associate { it.id to it.durationMs }
        entries.groupBy { it.playlistId }.mapValues { (_, items) -> items.sumOf { duration[it.trackId] ?: 0L } }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, keepAlive, emptyMap())

    val favoritesDuration: StateFlow<Long> = favorites
        .map { list -> list.sumOf { it.durationMs } }
        .stateIn(viewModelScope, keepAlive, 0L)

    val query = MutableStateFlow("")
    val searchResults: StateFlow<SearchResults> = combine(tracks, query) { t, q -> TrackQueries.search(t, q) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, keepAlive, SearchResults.EMPTY)

    fun setQuery(value: String) {
        query.value = value
    }

    fun setSortOrder(order: SortOrder) {
        sortOrder.value = order
    }

    fun scan() {
        viewModelScope.launch { repo.scan() }
    }

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch { repo.setFavorite(trackId, trackId !in favoriteIds.value) }
    }

    /** Creates a playlist and optionally puts a track in it right away. */
    fun createPlaylist(name: String, addTrackId: Long? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repo.createPlaylist(name) ?: return@launch
            if (addTrackId != null) repo.addToPlaylist(id, addTrackId)
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        viewModelScope.launch { repo.renamePlaylist(id, name) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { repo.deletePlaylist(id) }
    }

    fun addToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { repo.addToPlaylist(playlistId, trackId) }
    }

    fun removeFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { repo.removeFromPlaylist(playlistId, trackId) }
    }

    fun playlistTracks(id: Long): Flow<List<Track>> =
        if (id == FAVORITES_ID) favorites
        else combine(tracks, repo.playlistTrackIds(id)) { t, ids -> TrackQueries.resolve(ids, t) }
}
