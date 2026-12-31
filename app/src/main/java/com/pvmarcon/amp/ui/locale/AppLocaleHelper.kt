package com.pvmarcon.amp.ui.locale

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import com.pvmarcon.amp.domain.model.AppLanguage
import java.util.Locale

/**
 * Synchronous locale persistence and context wrapping so `attachBaseContext()`
 * can apply the chosen [AppLanguage] without blocking on DataStore or flashing
 * the device's default locale.
 */
object AppLocaleHelper {
    private const val PREFS_NAME = "amp_locale_sync"
    private const val KEY_APP_LANGUAGE = "app_language"

    fun loadSync(context: Context): AppLanguage {
        val tag = context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_APP_LANGUAGE, AppLanguage.ENGLISH.tag)
        return AppLanguage.fromTag(tag)
    }

    fun saveSync(context: Context, language: AppLanguage) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_LANGUAGE, language.tag)
            .apply()
    }

    fun toLocale(language: AppLanguage): Locale = when (language) {
        AppLanguage.ENGLISH -> Locale.ENGLISH
        AppLanguage.PORTUGUESE_BR -> Locale("pt", "BR")
    }

    fun wrapContext(
        base: Context,
        language: AppLanguage = loadSync(base)
    ): Context {
        val locale = toLocale(language)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    fun localizedContext(context: Context): Context =
        wrapContext(context, loadSync(context))
}
