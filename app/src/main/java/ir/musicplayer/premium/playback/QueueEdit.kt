package ir.musicplayer.premium.playback

import androidx.media3.common.Player

/**
 * Pure helpers for queue editing. Media3 stays the source of truth; these functions model what
 * Media3 does so the behaviour can be unit-tested and so invalid requests never reach the player.
 */
object QueueEdit {

    fun canMove(size: Int, from: Int, to: Int): Boolean =
        from in 0 until size && to in 0 until size && from != to

    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (!canMove(list.size, from, to)) return list
        val m = list.toMutableList()
        m.add(to, m.removeAt(from))
        return m
    }

    fun <T> removeAt(list: List<T>, index: Int): List<T> =
        if (index in list.indices) list.filterIndexed { i, _ -> i != index } else list

    /** Index of the playing item after item [from] is moved to position [to]. */
    fun indexAfterMove(current: Int, from: Int, to: Int): Int = when {
        current == from -> to
        from < current && to >= current -> current - 1
        from > current && to <= current -> current + 1
        else -> current
    }

    /**
     * Index of the playing item after [removed] is deleted from a queue of [sizeBefore] items.
     * Reference model: if the playing item itself is removed, the item after it takes its index; if it was
     * the last one the model points at the new last item (-1 when the queue becomes empty). The real
     * behaviour is always whatever Media3 reports; the UI never relies on this model at runtime.
     */
    fun indexAfterRemove(current: Int, removed: Int, sizeBefore: Int): Int = when {
        sizeBefore <= 1 && removed == current -> -1
        removed < current -> current - 1
        removed == current -> current.coerceAtMost(sizeBefore - 2)
        else -> current
    }
}

/** Mirrors how the UI decides "is playing" from raw Media3 values (STATE_IDLE=1, BUFFERING=2, READY=3, ENDED=4). */
object PlayerStateMapper {
    fun isPlaying(playWhenReady: Boolean, playbackState: Int): Boolean =
        playWhenReady && playbackState != Player.STATE_ENDED && playbackState != Player.STATE_IDLE

    fun isBuffering(playbackState: Int): Boolean = playbackState == Player.STATE_BUFFERING
}
