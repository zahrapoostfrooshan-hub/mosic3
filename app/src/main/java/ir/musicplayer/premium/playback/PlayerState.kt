package ir.musicplayer.premium.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import ir.musicplayer.premium.data.Track
import kotlin.random.Random

/** Repeat modes. The numbers match androidx.media3 Player.REPEAT_MODE_* (0 = off, 1 = one, 2 = all). */
enum class RepeatMode(val exoValue: Int) {
    OFF(0), ONE(1), ALL(2);

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    companion object {
        fun fromExo(value: Int): RepeatMode = values().firstOrNull { it.exoValue == value } ?: OFF
    }
}

object QueueLogic {
    fun clampStart(index: Int, size: Int): Int =
        if (size <= 0) 0 else index.coerceIn(0, size - 1)

    fun randomStart(size: Int, random: Random = Random.Default): Int =
        if (size <= 0) 0 else random.nextInt(size)
}

data class QueueItem(val id: Long, val title: String, val artist: String)

data class PlayerUiState(
    val connected: Boolean = false,
    val currentId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val queue: List<QueueItem> = emptyList(),
    val currentIndex: Int = -1
)

fun Track.toMediaItem(): MediaItem =
    MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist.ifBlank { null })
                .setAlbumTitle(album.ifBlank { null })
                .build()
        )
        .build()
