package ir.musicplayer.premium.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(val code: String) {
    FA("fa"), EN("en");

    companion object {
        /** Persian is the default when nothing (or something unknown) is stored. */
        fun fromCode(code: String?): AppLanguage = values().firstOrNull { it.code == code } ?: FA
    }
}

enum class ThemeMode { DARK, LIGHT, SYSTEM }

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(readTheme())
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()

    private val _minDurationSec = MutableStateFlow(sp.getInt(KEY_MIN_DURATION, 0))
    val minDurationSec: StateFlow<Int> = _minDurationSec.asStateFlow()

    private val _pauseOnNoisy = MutableStateFlow(sp.getBoolean(KEY_NOISY, true))
    val pauseOnNoisy: StateFlow<Boolean> = _pauseOnNoisy.asStateFlow()

    private val effectStore = EffectSettingsStore(SharedPrefsStore(sp))
    private val _effects = MutableStateFlow(effectStore.load())
    val effects: StateFlow<EffectSettings> = _effects.asStateFlow()

    /** Applies [transform] to the current effect settings, persists and publishes the result. */
    fun updateEffects(transform: (EffectSettings) -> EffectSettings) {
        val updated = transform(_effects.value)
        effectStore.save(updated)
        _effects.value = updated
    }

    val language: AppLanguage get() = readLanguage(sp.getString(KEY_LANG, null))

    fun setLanguage(language: AppLanguage) {
        sp.edit().putString(KEY_LANG, language.code).commit()
    }

    fun setTheme(mode: ThemeMode) {
        sp.edit().putString(KEY_THEME, mode.name).apply()
        _theme.value = mode
    }

    fun setMinDurationSec(sec: Int) {
        sp.edit().putInt(KEY_MIN_DURATION, sec).apply()
        _minDurationSec.value = sec
    }

    fun setPauseOnNoisy(enabled: Boolean) {
        sp.edit().putBoolean(KEY_NOISY, enabled).apply()
        _pauseOnNoisy.value = enabled
    }

    private fun readTheme(): ThemeMode =
        ThemeMode.values().firstOrNull { it.name == sp.getString(KEY_THEME, null) } ?: ThemeMode.DARK

    private fun readLanguage(code: String?) = AppLanguage.fromCode(code)

    companion object {
        private const val FILE = "settings"
        private const val KEY_LANG = "language"
        private const val KEY_THEME = "theme"
        private const val KEY_MIN_DURATION = "min_duration_sec"
        private const val KEY_NOISY = "pause_on_noisy"

        fun readLanguage(context: Context): AppLanguage =
            AppLanguage.fromCode(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_LANG, null))
    }
}

private class SharedPrefsStore(private val sp: android.content.SharedPreferences) : KeyValueStore {
    override fun get(key: String): String? = sp.getString(key, null)
    override fun putAll(values: Map<String, String>) {
        val editor = sp.edit()
        values.forEach { (k, v) -> editor.putString(k, v) }
        editor.apply()
    }
}
