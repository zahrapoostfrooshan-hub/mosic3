package ir.musicplayer.premium.audio

import ir.musicplayer.premium.data.EqPreset
import java.util.Locale
import kotlin.math.ln
import kotlin.math.roundToInt

/** Pure equalizer maths: no Android classes, fully unit-testable. */
object EqLogic {
    /** Frequencies (Hz) at which the preset gains in EqPreset are defined. */
    val REFERENCE_HZ = listOf(60, 230, 910, 3600, 14000)

    /** Minimum number of bands for which presets make sense. */
    const val MIN_BANDS_FOR_PRESETS = 3

    /**
     * Adapts a preset to the bands a device really has.
     * Gains are interpolated on a log-frequency axis, converted to millibels and clamped to the device range.
     */
    fun mapPreset(preset: EqPreset, centerHz: List<Int>, minMb: Int, maxMb: Int): List<Int> {
        val gains = preset.gainsDb ?: return centerHz.map { 0.coerceIn(minMb, maxMb) }
        return centerHz.map { hz ->
            val db = interpolate(gains, hz.toDouble())
            (db * 100.0).roundToInt().coerceIn(minMb, maxMb)
        }
    }

    private fun interpolate(gains: List<Double>, hz: Double): Double {
        val ref = REFERENCE_HZ
        if (hz <= ref.first()) return gains.first()
        if (hz >= ref.last()) return gains.last()
        for (i in 0 until ref.size - 1) {
            if (hz <= ref[i + 1]) {
                val t = (ln(hz) - ln(ref[i].toDouble())) / (ln(ref[i + 1].toDouble()) - ln(ref[i].toDouble()))
                return gains[i] + (gains[i + 1] - gains[i]) * t
            }
        }
        return gains.last()
    }

    /** Validates stored levels against the device; null means "not usable, fall back to the preset". */
    fun sanitizeLevels(stored: List<Int>, bandCount: Int, minMb: Int, maxMb: Int): List<Int>? =
        if (stored.size == bandCount && bandCount > 0) stored.map { it.coerceIn(minMb, maxMb) } else null

    /** Splits a centre frequency (milliHertz, as reported by Android) into a display number and a kHz flag. */
    fun frequencyLabel(milliHz: Int): Pair<String, Boolean> {
        val hz = milliHz / 1000.0
        return if (hz < 1000.0) {
            Pair(hz.roundToInt().toString(), false)
        } else {
            val k = hz / 1000.0
            val text = if (k >= 10.0 || k == k.roundToInt().toDouble()) k.roundToInt().toString()
            else String.format(Locale.US, "%.1f", k)
            Pair(text, true)
        }
    }

    /** "+3.0", "-1.5", "0.0" for a level in millibels. */
    fun decibelText(mb: Int): String {
        val db = mb / 100.0
        return if (mb > 0) String.format(Locale.US, "+%.1f", db) else String.format(Locale.US, "%.1f", if (mb == 0) 0.0 else db)
    }
}
