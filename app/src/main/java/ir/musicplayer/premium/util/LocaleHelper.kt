package ir.musicplayer.premium.util

import android.content.Context
import android.content.res.Configuration
import ir.musicplayer.premium.data.Prefs
import java.util.Locale

object LocaleHelper {
    /** Wraps a context so resources and layout direction follow the in-app language choice. */
    fun wrap(base: Context): Context {
        val locale = Locale(Prefs.readLanguage(base).code)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
