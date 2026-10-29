package ir.musicplayer.premium.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.musicplayer.premium.MusicApp
import ir.musicplayer.premium.data.Track
import ir.musicplayer.premium.playback.QueueLogic
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    private val conn = (app as MusicApp).playback
    private val repo = (app as MusicApp).repository

    val state = conn.state
    val position = conn.position
    val errors = conn.errors

    init {
        conn.connect()
        viewModelScope.launch {
            conn.state.map { it.currentId }.distinctUntilChanged().filterNotNull().collect { repo.markPlayed(it) }
        }
    }

    fun play(tracks: List<Track>, index: Int) = conn.play(tracks, index)

    fun shufflePlay(tracks: List<Track>) =
        conn.play(tracks, QueueLogic.randomStart(tracks.size), shuffle = true)

    fun togglePlayPause() = conn.togglePlayPause()
    fun next() = conn.next()
    fun previous() = conn.previous()
    fun seekTo(ms: Long) = conn.seekTo(ms)
    fun toggleShuffle() = conn.toggleShuffle()
    fun cycleRepeat() = conn.cycleRepeat()
    fun skipTo(index: Int) = conn.skipTo(index)
    fun playNext(track: Track) = conn.playNext(track)
    fun enqueue(track: Track) = conn.enqueue(track)
    fun removeFromQueue(index: Int) = conn.removeFromQueue(index)
    fun moveQueueItem(from: Int, to: Int) = conn.moveQueueItem(from, to)
    fun clearQueue() = conn.clearQueue()
}
