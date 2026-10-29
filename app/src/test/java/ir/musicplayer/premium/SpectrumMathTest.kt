package ir.musicplayer.premium

import ir.musicplayer.premium.audio.SpectrumMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpectrumMathTest {

    @Test fun silenceGivesZeroBars() {
        val bars = SpectrumMath.toBars(ByteArray(256), 32)
        assertEquals(32, bars.size)
        assertTrue(bars.all { it == 0f })
    }

    @Test fun tooSmallInputIsSafe() {
        assertEquals(8, SpectrumMath.toBars(ByteArray(2), 8).size)
        assertEquals(0, SpectrumMath.toBars(ByteArray(256), 0).size)
    }

    @Test fun lowFrequencyEnergyLightsLowBarsOnly() {
        val fft = ByteArray(256)
        fft[4] = 100 // bin 2
        val bars = SpectrumMath.toBars(fft, 32)
        assertTrue(bars[4] > 0.5f)
        assertEquals(0f, bars[20], 0f)
        assertTrue(bars.all { it in 0f..1f })
    }

    @Test fun barsFallGentlyInsteadOfJumpingToZero() {
        val previous = FloatArray(32) { 1f }
        val bars = SpectrumMath.toBars(ByteArray(256), 32, previous)
        assertEquals(0.82f, bars[0], 0.001f)
    }
}
