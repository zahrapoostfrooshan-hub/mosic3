package ir.musicplayer.premium

import ir.musicplayer.premium.data.AppLanguage
import ir.musicplayer.premium.playback.QueueLogic
import ir.musicplayer.premium.playback.RepeatMode
import ir.musicplayer.premium.util.Formatters
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackLogicTest {

    @Test fun repeatModeCyclesOffAllOneOff() {
        assertEquals(RepeatMode.ALL, RepeatMode.OFF.next())
        assertEquals(RepeatMode.ONE, RepeatMode.ALL.next())
        assertEquals(RepeatMode.OFF, RepeatMode.ONE.next())
    }

    @Test fun repeatModeMapsToPlayerConstants() {
        assertEquals(RepeatMode.OFF, RepeatMode.fromExo(0))
        assertEquals(RepeatMode.ONE, RepeatMode.fromExo(1))
        assertEquals(RepeatMode.ALL, RepeatMode.fromExo(2))
        assertEquals(RepeatMode.OFF, RepeatMode.fromExo(42))
    }

    @Test fun clampStartStaysInsideQueue() {
        assertEquals(0, QueueLogic.clampStart(-3, 5))
        assertEquals(4, QueueLogic.clampStart(9, 5))
        assertEquals(2, QueueLogic.clampStart(2, 5))
        assertEquals(0, QueueLogic.clampStart(3, 0))
    }

    @Test fun randomStartIsAlwaysAValidIndex() {
        val random = Random(1234)
        repeat(200) {
            val i = QueueLogic.randomStart(7, random)
            assertTrue(i in 0..6)
        }
        assertEquals(0, QueueLogic.randomStart(0))
    }

    @Test fun durationFormatting() {
        assertEquals("0:00", Formatters.duration(0))
        assertEquals("3:20", Formatters.duration(200_000))
        assertEquals("1:02:03", Formatters.duration(3_723_000))
        assertEquals("0:00", Formatters.duration(-500))
    }

    @Test fun persianIsTheDefaultLanguage() {
        assertEquals(AppLanguage.FA, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.FA, AppLanguage.fromCode("de"))
    }

    @Test fun languageCodesRoundTrip() {
        AppLanguage.values().forEach { assertEquals(it, AppLanguage.fromCode(it.code)) }
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("en"))
    }
}
