package com.phamthang.base.data.local

import android.content.Context
import androidx.core.content.edit
import com.phamthang.base.domain.repository.LanguagePreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class LanguagePreferencesRepositoryImpl @Inject constructor(
    @param:ApplicationContext context: Context,
) : LanguagePreferencesRepository {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun getLanguageCode(): String =
        prefs.getString(KEY_LANGUAGE, "").orEmpty()

    override fun getLanguageName(): String =
        prefs.getString(KEY_LANGUAGE_NAME, "").orEmpty()

    override fun saveLanguage(code: String?, name: String?) {
        prefs.edit {
            if (!code.isNullOrEmpty()) {
                putString(KEY_LANGUAGE, code)
            }
            putString(KEY_LANGUAGE_NAME, name)
        }
    }

    override fun markLanguageOpened() {
        prefs.edit { putBoolean(KEY_OPEN_LANGUAGE, true) }
    }

    override fun isLanguageOpened(): Boolean =
        prefs.getBoolean(KEY_OPEN_LANGUAGE, false)

    private companion object {
        const val PREFS_NAME = "MY_PRE"
        const val KEY_LANGUAGE = "KEY_LANGUAGE"
        const val KEY_LANGUAGE_NAME = "KEY_LANGUAGE_NAME"
        const val KEY_OPEN_LANGUAGE = "openLanguage"
    }
}
