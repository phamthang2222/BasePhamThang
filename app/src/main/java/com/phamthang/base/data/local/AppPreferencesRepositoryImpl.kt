package com.phamthang.base.data.local

import android.content.Context
import androidx.core.content.edit
import com.phamthang.base.domain.repository.AppPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AppPreferencesRepositoryImpl @Inject constructor(
    @param:ApplicationContext context: Context,
) : AppPreferencesRepository {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override var isFirstOpenApp: Boolean
        get() = prefs.getBoolean(KEY_FIRST_OPEN_APP, true)
        set(value) = prefs.edit { putBoolean(KEY_FIRST_OPEN_APP, value) }

    override var countRatingAppear: Int
        get() = prefs.getInt(KEY_RATING_APPEAR, 1)
        set(value) = prefs.edit { putInt(KEY_RATING_APPEAR, value) }

    override fun increaseCountRatingAppear() {
        val current = prefs.getInt(KEY_RATING_APPEAR, 1)
        prefs.edit { putInt(KEY_RATING_APPEAR, current + 1) }
    }

    override var isLauncherSetupDone: Boolean
        get() = prefs.getBoolean(KEY_LAUNCHER_SETUP_DONE, false)
        set(value) = prefs.edit { putBoolean(KEY_LAUNCHER_SETUP_DONE, value) }

    override var isRated: Boolean
        get() = prefs.getBoolean(KEY_APP_RATED, false)
        set(value) = prefs.edit { putBoolean(KEY_APP_RATED, value) }

    private companion object {
        const val PREFS_NAME = "SharePrefConfigApp"
        const val KEY_FIRST_OPEN_APP = "FIRST_OPEN_APP"
        const val KEY_RATING_APPEAR = "RatingAppear"
        const val KEY_APP_RATED = "APP_RATED"
        const val KEY_LAUNCHER_SETUP_DONE = "LAUNCHER_SETUP_DONE"
    }
}
