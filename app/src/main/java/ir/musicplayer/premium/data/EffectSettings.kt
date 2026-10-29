package ir.musicplayer.premium.data

enum class VisualizerStyle(val id: String) {
    BARS("bars"), CIRCLE("circle"), OFF("off");

    companion object {
        fun fromId(id: String?): VisualizerStyle = values().firstOrNull { it.id == id } ?: BARS
    }
}

/** Equalizer presets. Gains (dB) are defined at the reference frequencies in EqLogic.REFERENCE_HZ. */
enum class EqPreset(val id: String, val gainsDb: List<Double>?) {
    NORMAL("normal", listOf(0.0, 0.0, 0.0, 0.0, 0.0)),
    BASS_BOOST("bass_boost", listOf(6.0, 4.0, 1.0, 0.0, 0.0)),
    TREBLE_BOOST("treble_boost", listOf(0.0, 0.0, 0.0, 4.0, 6.0)),
    VOCAL("vocal", listOf(-2.0, 0.0, 3.0, 3.0, 1.0)),
    CLASSICAL("classical", listOf(4.0, 2.0, -2.0, 2.0, 3.0)),
    ROCK("rock", listOf(5.0, 3.0, -1.0, 3.0, 5.0)),
    POP("pop", listOf(-1.0, 2.0, 4.0, 2.0, -1.0)),
    CUSTOM("custom", null);

    companion object {
        fun fromId(id: String?): EqPreset = values().firstOrNull { it.id == id } ?: NORMAL
        val selectable: List<EqPreset> get() = values().filter { it.gainsDb != null }
    }
}

data class EffectSettings(
    val eqEnabled: Boolean = false,
    val preset: EqPreset = EqPreset.NORMAL,
    /** Band levels in millibels; empty until the user changes a band on a device. */
    val bandLevels: List<Int> = emptyList(),
    val bassEnabled: Boolean = false,
    /** 0..1000, the range used by android.media.audiofx.BassBoost. */
    val bassStrength: Int = 500,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.BARS,
    val animationsEnabled: Boolean = true
)

/** Minimal storage abstraction so persistence logic can be unit-tested without Android. */
interface KeyValueStore {
    fun get(key: String): String?
    fun putAll(values: Map<String, String>)
}

class EffectSettingsStore(private val kv: KeyValueStore) {

    fun load(): EffectSettings {
        val d = EffectSettings()
        return EffectSettings(
            eqEnabled = kv.get(K_EQ)?.toBooleanStrictOrNull() ?: d.eqEnabled,
            preset = EqPreset.fromId(kv.get(K_PRESET)),
            bandLevels = decodeLevels(kv.get(K_LEVELS)) ?: emptyList(),
            bassEnabled = kv.get(K_BASS_ON)?.toBooleanStrictOrNull() ?: d.bassEnabled,
            bassStrength = kv.get(K_BASS_STRENGTH)?.toIntOrNull()?.coerceIn(0, 1000) ?: d.bassStrength,
            visualizerStyle = VisualizerStyle.fromId(kv.get(K_VIZ)),
            animationsEnabled = kv.get(K_ANIM)?.toBooleanStrictOrNull() ?: d.animationsEnabled
        )
    }

    fun save(s: EffectSettings) {
        kv.putAll(
            mapOf(
                K_EQ to s.eqEnabled.toString(),
                K_PRESET to s.preset.id,
                K_LEVELS to encodeLevels(s.bandLevels),
                K_BASS_ON to s.bassEnabled.toString(),
                K_BASS_STRENGTH to s.bassStrength.coerceIn(0, 1000).toString(),
                K_VIZ to s.visualizerStyle.id,
                K_ANIM to s.animationsEnabled.toString()
            )
        )
    }

    companion object {
        private const val K_EQ = "fx_eq_enabled"
        private const val K_PRESET = "fx_eq_preset"
        private const val K_LEVELS = "fx_eq_levels"
        private const val K_BASS_ON = "fx_bass_enabled"
        private const val K_BASS_STRENGTH = "fx_bass_strength"
        private const val K_VIZ = "fx_visualizer"
        private const val K_ANIM = "fx_animations"

        fun encodeLevels(levels: List<Int>): String = levels.joinToString(",")

        /** Returns null when the text is missing or contains anything that is not an integer. */
        fun decodeLevels(text: String?): List<Int>? {
            if (text.isNullOrBlank()) return null
            return text.split(",").map { it.trim().toIntOrNull() ?: return null }
        }
    }
}
