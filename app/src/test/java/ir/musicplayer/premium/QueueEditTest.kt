package ir.musicplayer.premium

import androidx.media3.common.Player
import ir.musicplayer.premium.playback.PlayerStateMapper
import ir.musicplayer.premium.playback.QueueEdit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueEditTest {
    private val q = listOf("a", "b", "c", "d")

    @Test fun moveReordersItems() {
        assertEquals(listOf("b", "c", "a", "d"), QueueEdit.move(q, 0, 2))
        assertEquals(listOf("d", "a", "b", "c"), QueueEdit.move(q, 3, 0))
    }

    @Test fun invalidMovesLeaveTheQueueUnchanged() {
        assertEquals(q, QueueEdit.move(q, 1, 1))
        assertEquals(q, QueueEdit.move(q, -1, 2))
        assertEquals(q, QueueEdit.move(q, 0, 4))
        assertFalse(QueueEdit.canMove(4, 0, 4))
        assertTrue(QueueEdit.canMove(4, 0, 3))
    }

    @Test fun removeDeletesOnlyTheRequestedItem() {
        assertEquals(listOf("a", "c", "d"), QueueEdit.removeAt(q, 1))
        assertEquals(q, QueueEdit.removeAt(q, 9))
    }

    @Test fun currentTrackFollowsMoves() {
        // current = "b" (1): moving "a" behind it shifts it forward; moving "d" in front shifts it back.
        assertEquals(0, QueueEdit.indexAfterMove(1, 0, 2))
        assertEquals(2, QueueEdit.indexAfterMove(1, 3, 0))
        // moving the current item itself
        assertEquals(2, QueueEdit.indexAfterMove(0, 0, 2))
        // unrelated move
        assertEquals(3, QueueEdit.indexAfterMove(3, 0, 2))
    }

    @Test fun currentTrackFollowsRemovals() {
        assertEquals(1, QueueEdit.indexAfterRemove(2, 0, 4))
        assertEquals(2, QueueEdit.indexAfterRemove(2, 3, 4))
        assertEquals(2, QueueEdit.indexAfterRemove(2, 2, 4))
        assertEquals(-1, QueueEdit.indexAfterRemove(0, 0, 1))
    }

    @Test fun playbackStateMapping() {
        assertTrue(PlayerStateMapper.isPlaying(true, Player.STATE_READY))
        assertTrue(PlayerStateMapper.isPlaying(true, Player.STATE_BUFFERING))
        assertFalse(PlayerStateMapper.isPlaying(true, Player.STATE_ENDED))
        assertFalse(PlayerStateMapper.isPlaying(true, Player.STATE_IDLE))
        assertFalse(PlayerStateMapper.isPlaying(false, Player.STATE_READY))
        assertTrue(PlayerStateMapper.isBuffering(Player.STATE_BUFFERING))
        assertFalse(PlayerStateMapper.isBuffering(Player.STATE_READY))
    }
}
