package com.phamthang.base.data.local

import android.content.Context
import androidx.core.content.edit
import com.phamthang.base.domain.preferences.AppPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AppPreferencesImpl @Inject constructor(
    @param:ApplicationContext context: Context
) : AppPreferences {

    private val sharePref = context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE)

    override var listThemeFree: Set<String>
        get() = sharePref.getStringSet(FREE_THEME_VOICE_LOCK_IDS, emptySet())?.toSet() ?: emptySet()
        set(value) = sharePref.edit { putStringSet(FREE_THEME_VOICE_LOCK_IDS, value) }

    override var isFirstOpenApp: Boolean
        get() = sharePref.getBoolean(FIRST_OPEN_APP, true)
        set(value) = sharePref.edit { putBoolean(FIRST_OPEN_APP, value) }

    override var countRatingAppear: Int
        get() = sharePref.getInt(RATING_APPEAR, 1)
        set(value) = sharePref.edit { putInt(RATING_APPEAR, value) }

    override fun increaseCountRatingAppear() {
        val value = sharePref.getInt(RATING_APPEAR, 1)
        sharePref.edit { putInt(RATING_APPEAR, value + 1) }
    }

    override var isRated: Boolean
        get() = sharePref.getBoolean(APP_RATED, false)
        set(value) = sharePref.edit { putBoolean(APP_RATED, value) }

    companion object {
        const val SHARED_PREF_NAME = "SharePrefConfigApp"
        const val FREE_THEME_VOICE_LOCK_IDS = "FREE_THEME_VOICE_LOCK_IDS"
        const val FIRST_OPEN_APP = "FIRST_OPEN_APP"
        const val RATING_APPEAR = "RatingAppear"
        const val APP_RATED = "APP_RATED"
    }
}
