package com.phamthang.base.domain.effect

interface EffectRepository {

    /** The effect that was chosen last, or null if there is none. */
    suspend fun loadChosen(): Result<Effect?>

    suspend fun saveChosen(effect: Effect): Result<Unit>
}
