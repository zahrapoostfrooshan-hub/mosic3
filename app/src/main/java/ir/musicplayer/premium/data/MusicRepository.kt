package ir.musicplayer.premium.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

sealed interface ScanState {
    object Idle : ScanState
    object Scanning : ScanState
    data class Done(val count: Int) : ScanState
    object Failed : ScanState
}

class MusicRepository(
    private val context: Context,
    private val dao: MusicDao,
    private val prefs: Prefs
) {
    private val _tracks = MutableStateFlow<List<Track>>(emptyList())
    val tracks: StateFlow<List<Track>> = _tracks.asStateFlow()

    private val _scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    val scanState: StateFlow<ScanState> = _scanState.asStateFlow()

    val favoriteIds: Flow<List<Long>> = dao.favoriteIds()
    val playlists: Flow<List<PlaylistSummary>> = dao.playlists()
    val recentIds: Flow<List<Long>> = dao.recentIds()
    val allPlaylistEntries: Flow<List<PlaylistTrackEntity>> = dao.allPlaylistTracks()

    suspend fun scan() {
        if (_scanState.value == ScanState.Scanning) return
        _scanState.value = ScanState.Scanning
        _scanState.value = try {
            val list = withContext(Dispatchers.IO) {
                MediaStoreScanner.scan(context, prefs.minDurationSec.value * 1000L)
            }
            _tracks.value = list
            ScanState.Done(list.size)
        } catch (e: Exception) {
            ScanState.Failed
        }
    }

    suspend fun setFavorite(trackId: Long, favorite: Boolean) {
        if (favorite) dao.addFavorite(FavoriteEntity(trackId, System.currentTimeMillis()))
        else dao.removeFavorite(trackId)
    }

    suspend fun createPlaylist(name: String): Long? {
        val clean = PlaylistRules.normalizeName(name) ?: return null
        return dao.insertPlaylist(PlaylistEntity(name = clean, createdAt = System.currentTimeMillis()))
    }

    suspend fun renamePlaylist(id: Long, name: String) {
        val clean = PlaylistRules.normalizeName(name) ?: return
        dao.renamePlaylist(id, clean)
    }

    suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)

    suspend fun addToPlaylist(playlistId: Long, trackId: Long) =
        dao.addToPlaylist(PlaylistTrackEntity(playlistId, trackId, System.currentTimeMillis()))

    suspend fun removeFromPlaylist(playlistId: Long, trackId: Long) =
        dao.removeFromPlaylist(playlistId, trackId)

    fun playlistTrackIds(playlistId: Long): Flow<List<Long>> = dao.playlistTrackIds(playlistId)

    suspend fun markPlayed(trackId: Long) = dao.upsertRecent(RecentEntity(trackId, System.currentTimeMillis()))
}
