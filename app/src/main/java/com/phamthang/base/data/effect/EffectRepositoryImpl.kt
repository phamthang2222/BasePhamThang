package com.phamthang.base.data.effect

import android.content.Context
import androidx.core.content.edit
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class EffectRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : EffectRepository {

    private val preferences by lazy { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) }

    override suspend fun loadChosen(): Result<Effect?> = withContext(Dispatchers.IO) {
        runCatching {
            val name = preferences.getString(KEY_CHOSEN, null)
            Effect.entries.find { it.name == name }
        }
    }

    override suspend fun saveChosen(effect: Effect): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { preferences.edit { putString(KEY_CHOSEN, effect.name) } }
    }

    private companion object {
        const val FILE_NAME = "effects"
        const val KEY_CHOSEN = "chosen"
    }
}
