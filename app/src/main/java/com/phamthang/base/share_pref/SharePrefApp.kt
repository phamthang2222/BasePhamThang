package com.phamthang.base.share_pref

import android.content.Context
import androidx.core.content.edit
import com.phamthang.base.model.game.ArrowSpeed
import com.phamthang.base.model.game.ArrowStyle
import com.phamthang.base.model.game.ExitEffectTheme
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
        const val GAME_ARROW_SPEED = "GAME_ARROW_SPEED"
        const val GAME_ARROW_STYLE = "GAME_ARROW_STYLE"
        const val GAME_EXIT_SPARKLE_ENABLED = "GAME_EXIT_SPARKLE_ENABLED"
        const val GAME_EXIT_EFFECT_THEME = "GAME_EXIT_EFFECT_THEME"
        const val HOME_LIVES = "HOME_LIVES"
        const val SOUND_ENABLED = "SOUND_ENABLED"
        const val LEVEL_STARS_PREFIX = "LEVEL_STARS_"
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

    var arrowSpeed: ArrowSpeed
        get() = ArrowSpeed.fromName(sharePref.getString(GAME_ARROW_SPEED, ArrowSpeed.NORMAL.name))
        set(value) {
            sharePref.edit { putString(GAME_ARROW_SPEED, value.name) }
        }

    var arrowStyle: ArrowStyle
        get() = ArrowStyle.fromName(sharePref.getString(GAME_ARROW_STYLE, ArrowStyle.CLASSIC.name))
        set(value) {
            sharePref.edit { putString(GAME_ARROW_STYLE, value.name) }
        }

    var isExitSparkleEnabled: Boolean
        get() = sharePref.getBoolean(GAME_EXIT_SPARKLE_ENABLED, true)
        set(value) {
            sharePref.edit { putBoolean(GAME_EXIT_SPARKLE_ENABLED, value) }
        }

    var exitEffectTheme: ExitEffectTheme
        get() = ExitEffectTheme.fromName(sharePref.getString(GAME_EXIT_EFFECT_THEME, ExitEffectTheme.SPARKLE.name))
        set(value) {
            sharePref.edit { putString(GAME_EXIT_EFFECT_THEME, value.name) }
        }

    var homeLives: Int
        get() = sharePref.getInt(HOME_LIVES, 5).coerceIn(0, 99)
        set(value) {
            sharePref.edit { putInt(HOME_LIVES, value.coerceIn(0, 99)) }
        }

    var isSoundEnabled: Boolean
        get() = sharePref.getBoolean(SOUND_ENABLED, true)
        set(value) {
            sharePref.edit { putBoolean(SOUND_ENABLED, value) }
        }

    fun getLevelStars(levelNumber: Int): Int {
        val key = "$LEVEL_STARS_PREFIX$levelNumber"
        return if (sharePref.contains(key)) {
            sharePref.getInt(key, 0).coerceIn(0, 3)
        } else if (levelNumber in getCompletedLevels()) {
            3
        } else {
            0
        }
    }

    fun setLevelStars(levelNumber: Int, stars: Int) {
        sharePref.edit {
            putInt("$LEVEL_STARS_PREFIX$levelNumber", stars.coerceIn(0, 3))
        }
    }

    fun saveBestLevelStars(levelNumber: Int, earnedStars: Int) {
        val clamped = earnedStars.coerceIn(1, 3)
        val key = "$LEVEL_STARS_PREFIX$levelNumber"
        val existing = if (sharePref.contains(key)) {
            sharePref.getInt(key, 0).coerceIn(0, 3)
        } else {
            0
        }
        if (clamped > existing) {
            sharePref.edit { putInt(key, clamped) }
        }
    }

    fun getAllLevelStars(totalLevels: Int): Map<Int, Int> {
        val completed = getCompletedLevels()
        val result = HashMap<Int, Int>(totalLevels)
        for (level in 1..totalLevels) {
            val key = "$LEVEL_STARS_PREFIX$level"
            val stars = if (sharePref.contains(key)) {
                sharePref.getInt(key, 0).coerceIn(0, 3)
            } else if (level in completed) {
                3
            } else {
                0
            }
            if (stars > 0) {
                result[level] = stars
            }
        }
        return result
    }
}