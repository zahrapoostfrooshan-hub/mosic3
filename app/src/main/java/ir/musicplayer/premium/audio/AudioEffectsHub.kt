package ir.musicplayer.premium.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import ir.musicplayer.premium.data.EqPreset
import ir.musicplayer.premium.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What the device actually offers for the current audio session (UI reads this, never assumes). */
data class EffectsState(
    /** True once the hub has been attached to a valid audio session at least once. */
    val attached: Boolean = false,
    val eqSupported: Boolean = false,
    /** Band centre frequencies in milliHertz, as reported by the device. */
    val bandCentersMilliHz: List<Int> = emptyList(),
    val minLevelMb: Int = 0,
    val maxLevelMb: Int = 0,
    val levelsMb: List<Int> = emptyList(),
    val bassSupported: Boolean = false,
    val bassStrengthSupported: Boolean = false
)

/**
 * Owns the single Equalizer / BassBoost / Visualizer instances for the playback session.
 * Everything is created in try/catch: effects are optional on Android and may be missing or
 * throw on some devices. Call all methods from the main thread.
 */
class AudioEffectsHub(private val context: Context, private val prefs: Prefs) {

    private var sessionId = -1
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var visualizer: Visualizer? = null
    private var visualizerUsers = 0

    private val _state = MutableStateFlow(EffectsState())
    val state: StateFlow<EffectsState> = _state.asStateFlow()

    /** Attaches (or re-attaches) the effects to [session]. Never creates duplicates. */
    fun attach(session: Int) {
        if (session <= 0) return // 0 would be the global output mix; never touch it
        if (session == sessionId && (equalizer != null || bassBoost != null)) return
        releaseEffects()
        sessionId = session
        val settings = prefs.effects.value

        equalizer = try { Equalizer(0, session) } catch (e: Exception) { null }
        bassBoost = try { BassBoost(0, session) } catch (e: Exception) { null }

        var next = EffectsState(attached = true)
        equalizer?.let { eq ->
            try {
                val bandCount = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val min = range[0].toInt()
                val max = range[1].toInt()
                val centers = (0 until bandCount).map { eq.getCenterFreq(it.toShort()) }
                val levels = EqLogic.sanitizeLevels(settings.bandLevels, bandCount, min, max)
                    ?: EqLogic.mapPreset(
                        if (settings.preset == EqPreset.CUSTOM) EqPreset.NORMAL else settings.preset,
                        centers.map { it / 1000 }, min, max
                    )
                next = next.copy(
                    eqSupported = bandCount > 0,
                    bandCentersMilliHz = centers,
                    minLevelMb = min,
                    maxLevelMb = max,
                    levelsMb = levels
                )
            } catch (e: Exception) {
                runCatching { eq.release() }
                equalizer = null
            }
        }
        bassBoost?.let { bb ->
            try {
                next = next.copy(bassSupported = true, bassStrengthSupported = bb.strengthSupported)
            } catch (e: Exception) {
                runCatching { bb.release() }
                bassBoost = null
            }
        }
        _state.value = next
        applyEqualizer()
        applyBass()
        if (visualizerUsers > 0) recreateVisualizer()
    }

    /** Releases every effect. The service calls this when it is destroyed. */
    fun release() {
        releaseEffects()
        releaseVisualizerInstance()
        sessionId = -1
        _state.value = EffectsState()
    }

    private fun releaseEffects() {
        equalizer?.let { runCatching { it.setEnabled(false); it.release() } }
        bassBoost?.let { runCatching { it.setEnabled(false); it.release() } }
        equalizer = null
        bassBoost = null
    }

    // ---- Equalizer ----------------------------------------------------------------------

    fun setEqEnabled(enabled: Boolean) {
        prefs.updateEffects { it.copy(eqEnabled = enabled) }
        applyEqualizer()
    }

    fun setBandLevel(index: Int, levelMb: Int) {
        val st = _state.value
        if (index !in st.levelsMb.indices) return
        val levels = st.levelsMb.toMutableList()
        levels[index] = levelMb.coerceIn(st.minLevelMb, st.maxLevelMb)
        _state.update { it.copy(levelsMb = levels) }
        prefs.updateEffects { it.copy(preset = EqPreset.CUSTOM, bandLevels = levels) }
        applyEqualizer()
    }

    fun applyPreset(preset: EqPreset) {
        val st = _state.value
        if (preset == EqPreset.CUSTOM || !st.eqSupported) return
        val levels = EqLogic.mapPreset(preset, st.bandCentersMilliHz.map { it / 1000 }, st.minLevelMb, st.maxLevelMb)
        _state.update { it.copy(levelsMb = levels) }
        prefs.updateEffects { it.copy(preset = preset, bandLevels = levels) }
        applyEqualizer()
    }

    fun resetEqualizer() = applyPreset(EqPreset.NORMAL)

    private fun applyEqualizer() {
        val eq = equalizer ?: return
        try {
            _state.value.levelsMb.forEachIndexed { i, level -> eq.setBandLevel(i.toShort(), level.toShort()) }
            eq.setEnabled(prefs.effects.value.eqEnabled)
        } catch (e: Exception) {
            // Some devices reject changes while the session is recreated; the next attach re-applies them.
        }
    }

    // ---- Bass boost ---------------------------------------------------------------------

    fun setBassEnabled(enabled: Boolean) {
        prefs.updateEffects { it.copy(bassEnabled = enabled) }
        applyBass()
    }

    fun setBassStrength(strength: Int) {
        prefs.updateEffects { it.copy(bassStrength = strength.coerceIn(0, 1000)) }
        applyBass()
    }

    private fun applyBass() {
        val bb = bassBoost ?: return
        try {
            val s = prefs.effects.value
            if (_state.value.bassStrengthSupported) bb.setStrength(s.bassStrength.toShort())
            bb.setEnabled(s.bassEnabled)
        } catch (e: Exception) {
            // Ignore: feature simply has no effect on this device.
        }
    }

    // ---- Visualizer (analyses our own player output; the microphone is not used) -----------

    fun hasVisualizerPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Reference-counted. Returns false when the visualizer cannot be used (permission/device). */
    fun acquireVisualizer(): Boolean {
        if (!hasVisualizerPermission()) return false
        if (visualizer == null) visualizer = createVisualizer()
        if (visualizer == null) return false
        visualizerUsers++
        return true
    }

    fun releaseVisualizer() {
        if (visualizerUsers > 0) visualizerUsers--
        if (visualizerUsers == 0) releaseVisualizerInstance()
    }

    /** Fills [buffer] (size must equal [fftSize]) with FFT data; false if unavailable. */
    fun readFft(buffer: ByteArray): Boolean = try {
        visualizer?.getFft(buffer) == Visualizer.SUCCESS
    } catch (e: Exception) {
        false
    }

    fun fftSize(): Int = try { visualizer?.getCaptureSize() ?: 0 } catch (e: Exception) { 0 }

    private fun createVisualizer(): Visualizer? {
        if (sessionId <= 0) return null
        return try {
            val v = Visualizer(sessionId)
            val range = Visualizer.getCaptureSizeRange()
            v.setCaptureSize(range[1].coerceAtMost(1024).coerceAtLeast(range[0]))
            v.setEnabled(true)
            v
        } catch (e: Exception) {
            null
        }
    }

    private fun recreateVisualizer() {
        releaseVisualizerInstance()
        visualizer = createVisualizer()
    }

    private fun releaseVisualizerInstance() {
        visualizer?.let { runCatching { it.setEnabled(false); it.release() } }
        visualizer = null
    }
}
