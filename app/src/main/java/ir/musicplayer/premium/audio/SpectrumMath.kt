package ir.musicplayer.premium.audio

import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max

/** Turns Android Visualizer FFT bytes into bar heights (0..1). Pure and unit-testable. */
object SpectrumMath {

    private val MAX_MAGNITUDE = 181.0 // 128 * sqrt(2): largest possible value for signed byte pairs

    /**
     * fft layout (Visualizer.getFft): [Re0, Re(n/2), Re1, Im1, Re2, Im2, ...].
     * Bins are grouped on a log-frequency scale so bass gets reasonable room.
     */
    fun toBars(fft: ByteArray, count: Int, previous: FloatArray? = null): FloatArray {
        val out = FloatArray(count.coerceAtLeast(0))
        val n = fft.size / 2
        if (count <= 0 || n < 3) return out
        val mags = FloatArray(n)
        for (k in 1 until n) {
            mags[k] = hypot(fft[2 * k].toDouble(), fft[2 * k + 1].toDouble()).toFloat()
        }
        val top = ln((n - 1).toDouble())
        for (b in 0 until count) {
            val lo = exp(top * b / count)
            val hi = exp(top * (b + 1) / count)
            val start = max(1, floor(lo).toInt())
            val end = max(start + 1, ceil(hi).toInt()).coerceAtMost(n)
            var peak = 0f
            for (k in start until end) if (mags[k] > peak) peak = mags[k]
            val level = (ln(1.0 + peak) / ln(1.0 + MAX_MAGNITUDE)).toFloat().coerceIn(0f, 1f)
            val prev = previous?.getOrNull(b) ?: 0f
            // Rise instantly, fall gently: feels responsive without flicker.
            out[b] = max(level, prev * 0.82f)
        }
        return out
    }
}
