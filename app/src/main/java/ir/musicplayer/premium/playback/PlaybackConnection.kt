package ir.musicplayer.premium.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import ir.musicplayer.premium.data.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * App-side handle to the playback service. There is exactly one instance (held by MusicApp),
 * so there is exactly one controller and no duplicate playback.
 */
class PlaybackConnection(context: Context) {

    private val context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var connecting = false
    private val pending = mutableListOf<(MediaController) -> Unit>()
    private var errorStreak = 0
    private var ticker: Job? = null

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val _position = MutableStateFlow(0L)
    val position: StateFlow<Long> = _position.asStateFlow()

    private val _errors = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val errors: SharedFlow<Unit> = _errors.asSharedFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refresh(rebuildQueue = events.contains(Player.EVENT_TIMELINE_CHANGED))
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) errorStreak = 0
        }

        override fun onPlayerError(error: PlaybackException) {
            handleError()
        }
    }

    fun connect() {
        if (controller != null || connecting) return
        connecting = true
        val token = SessionToken(context, ComponentName(context, ir.musicplayer.premium.playback.PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            connecting = false
            val c = try {
                future.get()
            } catch (e: Exception) {
                return@addListener
            }
            controller = c
            c.addListener(listener)
            refresh(rebuildQueue = true)
            pending.forEach { it(c) }
            pending.clear()
            startTicker()
        }, ContextCompat.getMainExecutor(context))
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                val c = controller
                if (c != null && c.isPlaying) _position.value = c.currentPosition.coerceAtLeast(0L)
                delay(400)
            }
        }
    }

    private fun refresh(rebuildQueue: Boolean) {
        val c = controller ?: return
        val item = c.currentMediaItem
        val prev = _state.value
        val queue = if (rebuildQueue || !prev.connected) {
            (0 until c.mediaItemCount).map { i -> c.getMediaItemAt(i).toQueueItem() }
        } else prev.queue
        val ps = c.playbackState
        _state.value = PlayerUiState(
            connected = true,
            currentId = item?.mediaId?.toLongOrNull(),
            title = item?.mediaMetadata?.title?.toString().orEmpty(),
            artist = item?.mediaMetadata?.artist?.toString().orEmpty(),
            album = item?.mediaMetadata?.albumTitle?.toString().orEmpty(),
            isPlaying = PlayerStateMapper.isPlaying(c.playWhenReady, ps),
            isBuffering = PlayerStateMapper.isBuffering(ps),
            durationMs = c.duration.let { if (it == C.TIME_UNSET) 0L else it },
            shuffle = c.shuffleModeEnabled,
            repeat = RepeatMode.fromExo(c.repeatMode),
            queue = queue,
            currentIndex = c.currentMediaItemIndex
        )
        _position.value = c.currentPosition.coerceAtLeast(0L)
    }

    private fun MediaItem.toQueueItem() = QueueItem(
        id = mediaId.toLongOrNull() ?: -1L,
        title = mediaMetadata.title?.toString().orEmpty(),
        artist = mediaMetadata.artist?.toString().orEmpty()
    )

    /** Damaged or unsupported file: tell the UI, then skip to the next track (but never loop forever). */
    private fun handleError() {
        val c = controller ?: return
        _errors.tryEmit(Unit)
        errorStreak++
        if (c.hasNextMediaItem() && errorStreak < c.mediaItemCount) {
            c.seekToNextMediaItem()
            c.prepare()
            c.play()
        } else {
            c.stop()
        }
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else {
            pending.add(block)
            connect()
        }
    }

    // ---- Actions -------------------------------------------------------------------------

    fun play(tracks: List<Track>, startIndex: Int, shuffle: Boolean? = null) {
        if (tracks.isEmpty()) return
        val items = tracks.map { it.toMediaItem() }
        val index = QueueLogic.clampStart(startIndex, items.size)
        withController { c ->
            errorStreak = 0
            if (shuffle != null) c.shuffleModeEnabled = shuffle
            c.setMediaItems(items, index, 0L)
            c.prepare()
            c.play()
        }
    }

    fun togglePlayPause() = withController { c ->
        if (c.isPlaying) {
            c.pause()
        } else {
            when (c.playbackState) {
                Player.STATE_IDLE -> c.prepare()
                Player.STATE_ENDED -> c.seekToDefaultPosition()
                else -> Unit
            }
            c.play()
        }
    }

    fun next() = withController { it.seekToNext() }
    fun previous() = withController { it.seekToPrevious() }

    fun seekTo(positionMs: Long) = withController {
        it.seekTo(positionMs)
        _position.value = positionMs
    }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = withController {
        it.repeatMode = RepeatMode.fromExo(it.repeatMode).next().exoValue
    }

    fun skipTo(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) {
            it.seekToDefaultPosition(index)
            it.play()
        }
    }

    fun playNext(track: Track) = withController { c ->
        if (c.mediaItemCount == 0) play(listOf(track), 0)
        else c.addMediaItem(c.currentMediaItemIndex + 1, track.toMediaItem())
    }

    fun enqueue(track: Track) = withController { c ->
        if (c.mediaItemCount == 0) play(listOf(track), 0)
        else c.addMediaItem(track.toMediaItem())
    }

    fun removeFromQueue(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) it.removeMediaItem(index)
    }

    /** Moves a queue item; Media3 keeps the playing track playing and updates the current index itself. */
    fun moveQueueItem(from: Int, to: Int) = withController {
        if (QueueEdit.canMove(it.mediaItemCount, from, to)) it.moveMediaItem(from, to)
    }

    fun clearQueue() = withController {
        it.clearMediaItems()
        errorStreak = 0
    }
}
