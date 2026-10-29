package ir.musicplayer.premium

import ir.musicplayer.premium.audio.EqLogic
import ir.musicplayer.premium.data.EqPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EqLogicTest {

    private val fiveBands = listOf(60, 230, 910, 3600, 14000)

    @Test fun presetMapsExactlyOnTheReferenceBands() {
        assertEquals(listOf(600, 400, 100, 0, 0), EqLogic.mapPreset(EqPreset.BASS_BOOST, fiveBands, -1500, 1500))
        assertEquals(listOf(0, 0, 0, 0, 0), EqLogic.mapPreset(EqPreset.NORMAL, fiveBands, -1500, 1500))
    }

    @Test fun presetIsClampedToTheDeviceLevelRange() {
        val levels = EqLogic.mapPreset(EqPreset.BASS_BOOST, fiveBands, -300, 300)
        assertEquals(listOf(300, 300, 100, 0, 0), levels)
        assertTrue(levels.all { it in -300..300 })
    }

    @Test fun presetAdaptsToADifferentNumberOfBands() {
        val levels = EqLogic.mapPreset(EqPreset.TREBLE_BOOST, listOf(100, 1000, 10000), -1500, 1500)
        assertEquals(3, levels.size)
        assertEquals(0, levels[0])
        assertTrue(levels[0] <= levels[1] && levels[1] <= levels[2])
        assertTrue(levels[2] in 450..650)
    }

    @Test fun customPresetAndEmptyBandsAreSafe() {
        assertEquals(listOf(0, 0), EqLogic.mapPreset(EqPreset.CUSTOM, listOf(100, 200), -1500, 1500))
        assertEquals(emptyList<Int>(), EqLogic.mapPreset(EqPreset.ROCK, emptyList(), -1500, 1500))
    }

    @Test fun deviceRangeNotContainingZeroStillYieldsValidLevels() {
        val levels = EqLogic.mapPreset(EqPreset.NORMAL, fiveBands, 100, 500)
        assertTrue(levels.all { it in 100..500 })
    }

    @Test fun everySelectablePresetProducesValidLevels() {
        EqPreset.selectable.forEach { p ->
            val levels = EqLogic.mapPreset(p, fiveBands, -1500, 1500)
            assertEquals(5, levels.size)
            assertTrue(levels.all { it in -1500..1500 })
        }
    }

    @Test fun storedLevelsAreOnlyUsedWhenTheyMatchTheDevice() {
        assertEquals(listOf(10, 20, 30), EqLogic.sanitizeLevels(listOf(10, 20, 30), 3, -1500, 1500))
        assertNull(EqLogic.sanitizeLevels(listOf(10, 20), 3, -1500, 1500))
        assertNull(EqLogic.sanitizeLevels(emptyList(), 0, -1500, 1500))
        assertEquals(listOf(1500, -1500), EqLogic.sanitizeLevels(listOf(9999, -9999), 2, -1500, 1500))
        assertNotNull(EqLogic.sanitizeLevels(listOf(0), 1, -1500, 1500))
    }

    @Test fun frequencyLabels() {
        assertEquals(Pair("60", false), EqLogic.frequencyLabel(60_000))
        assertEquals(Pair("230", false), EqLogic.frequencyLabel(230_000))
        assertEquals(Pair("3.6", true), EqLogic.frequencyLabel(3_600_000))
        assertEquals(Pair("14", true), EqLogic.frequencyLabel(14_000_000))
        assertEquals(Pair("1", true), EqLogic.frequencyLabel(1_000_000))
    }

    @Test fun decibelText() {
        assertEquals("+3.0", EqLogic.decibelText(300))
        assertEquals("-1.5", EqLogic.decibelText(-150))
        assertEquals("0.0", EqLogic.decibelText(0))
    }
}
