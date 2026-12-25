package com.phamthang.base.platform.locale

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import androidx.core.content.edit
import java.util.Locale

object LocaleHelper {

    private const val PREFS_NAME = "MY_PRE"
    private const val KEY_LANGUAGE = "KEY_LANGUAGE"
    private const val KEY_LANGUAGE_NAME = "KEY_LANGUAGE_NAME"

    private val SUPPORTED_LANGUAGES = listOf(
        "en", "hi", "es", "fr", "de", "in", "pt", "sw", "am", "zu", "yo", "af",
    )

    fun setLocale(context: Context): Context {
        val language = getPreLanguage(context)
        val langToApply = if (language.isBlank()) Locale.getDefault().toString() else language
        return changeLang(langToApply, context)
    }

    fun setLocaleSplash(context: Context): Context {
        val language = getPreLanguageSplash()
        val langToApply = if (language.isBlank()) Locale.getDefault().toString() else language
        return changeLang(langToApply, context)
    }

    private fun changeLang(languageCode: String, context: Context): Context {
        if (languageCode.isBlank()) return context

        val deviceLanguageParts = when {
            languageCode.contains("_") -> languageCode.split("_")
            languageCode.contains("-") -> languageCode.split("-")
            else -> listOf(languageCode)
        }
        val appLanguageCode = if (deviceLanguageParts.size > 1) {
            Locale(deviceLanguageParts[0], deviceLanguageParts[1])
        } else {
            Locale(deviceLanguageParts[0])
        }

        Locale.setDefault(appLanguageCode)
        val config = Configuration()
        config.setLocale(appLanguageCode)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.createConfigurationContext(config)
        } else {
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
            context
        }
    }

    fun saveLocale(context: Context, lang: String?) {
        setPreLanguage(context, lang)
    }

    fun getPreLanguage(context: Context): String {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return preferences.getString(KEY_LANGUAGE, "").orEmpty()
    }

    fun getPreLanguageSplash(): String {
        val defaultLang = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val locales = Resources.getSystem().configuration.locales
            if (locales.isEmpty) "" else locales[0].language
        } else {
            @Suppress("DEPRECATION")
            Resources.getSystem().configuration.locale.language
        }

        return if (!getLanguageApp().contains(defaultLang)) "en" else defaultLang
    }

    fun getPreLanguageName(context: Context): String {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return preferences.getString(KEY_LANGUAGE_NAME, "").orEmpty()
    }

    fun setPreLanguage(context: Context, language: String?) {
        if (language.isNullOrEmpty()) return
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        preferences.edit { putString(KEY_LANGUAGE, language) }
    }

    fun setPreLanguageName(context: Context, languageName: String?) {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        preferences.edit { putString(KEY_LANGUAGE_NAME, languageName) }
    }

    fun setLanguage(context: Context, language: String?, languageName: String?) {
        setPreLanguage(context, language)
        setPreLanguageName(context, languageName)
    }

    fun getLanguageApp(): List<String> = SUPPORTED_LANGUAGES
}
