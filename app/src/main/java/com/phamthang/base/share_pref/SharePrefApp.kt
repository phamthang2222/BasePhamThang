package com.phamthang.base.share_pref

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class SharePrefApp @Inject constructor(
    @ApplicationContext context: Context
) {
    companion object {
        const val SHARED_PREF_NAME = "SharePrefConfigApp"
        const val FREE_THEME_VOICE_LOCK_IDS = "FREE_THEME_VOICE_LOCK_IDS"

        const val FIRST_OPEN_APP = "FIRST_OPEN_APP"
        const val RATING_APPEAR = "RatingAppear"
        const val APP_RATED = "APP_RATED"

        const val COMPLETED_GAME_LEVELS = "COMPLETED_GAME_LEVELS"
        const val CURRENT_GAME_LEVEL = "CURRENT_GAME_LEVEL"
    }

    private val sharePref = context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE)


    var listThemeFree : Set<String>
        get() = sharePref.getStringSet(FREE_THEME_VOICE_LOCK_IDS, emptySet()) ?: emptySet()
        set(value) = sharePref.edit() { putStringSet(FREE_THEME_VOICE_LOCK_IDS, value) }
    // first open app
    var isFirstOpenApp : Boolean
        get() = sharePref.getBoolean(FIRST_OPEN_APP, true)
        set(value) = sharePref.edit() { putBoolean(FIRST_OPEN_APP, value) }

    var countRatingAppear : Int
        get() = sharePref.getInt(RATING_APPEAR, 1)
        set(value) = sharePref.edit {
            putInt(RATING_APPEAR, value)
        }

    fun increaseCountRatingAppear(){
        val value = sharePref.getInt(RATING_APPEAR, 1)
        sharePref.edit {
            putInt(RATING_APPEAR, value + 1)
        }
    }
    //rating
    var isRated : Boolean
        get() = sharePref.getBoolean(APP_RATED, false)
        set(value) { sharePref.edit { putBoolean(APP_RATED, value) } }

    var currentGameLevel: Int
        get() = sharePref.getInt(CURRENT_GAME_LEVEL, 1).coerceIn(1, 100)
        set(value) {
            sharePref.edit { putInt(CURRENT_GAME_LEVEL, value.coerceIn(1, 100)) }
        }

    fun getCompletedLevels(): Set<Int> {
        val raw = sharePref.getStringSet(COMPLETED_GAME_LEVELS, emptySet()) ?: emptySet()
        return raw.mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun markLevelCompleted(levelNumber: Int) {
        val updated = (sharePref.getStringSet(COMPLETED_GAME_LEVELS, emptySet()) ?: emptySet()).toMutableSet()
        updated.add(levelNumber.toString())
        val nextLevel = (levelNumber + 1).coerceAtMost(100)
        sharePref.edit {
            putStringSet(COMPLETED_GAME_LEVELS, updated)
            if (levelNumber >= currentGameLevel) {
                putInt(CURRENT_GAME_LEVEL, nextLevel)
            }
        }
    }
}