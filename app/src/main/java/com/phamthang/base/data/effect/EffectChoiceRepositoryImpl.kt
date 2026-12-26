package com.phamthang.base.data.effect

import android.content.Context
import androidx.core.content.edit
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectChoice
import com.phamthang.base.domain.effect.EffectChoiceRepository
import com.phamthang.base.domain.hand.HandGesture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class EffectChoiceRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : EffectChoiceRepository {

    private val preferences by lazy { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) }

    override suspend fun load(): Result<EffectChoice> = withContext(Dispatchers.IO) {
        runCatching {
            val effects = HandGesture.entries.mapNotNull { gesture ->
                when (val name = preferences.getString(gesture.name, null)) {
                    null -> EffectChoice.DEFAULT[gesture]
                    OFF -> null
                    // An effect that was renamed or removed falls back to the default.
                    else -> Effect.forGesture(gesture).find { it.name == name } ?: EffectChoice.DEFAULT[gesture]
                }
            }
            EffectChoice(effects.associateBy { it.gesture })
        }
    }

    override suspend fun save(choice: EffectChoice): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            preferences.edit {
                HandGesture.entries.forEach { putString(it.name, choice[it]?.name ?: OFF) }
            }
        }
    }

    private companion object {
        const val FILE_NAME = "effect_choice"
        const val OFF = "OFF"
    }
}
