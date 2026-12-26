package com.phamthang.base.domain.effect

/** Remembers which effects are chosen between visits. */
interface EffectChoiceRepository {
    suspend fun load(): Result<EffectChoice>
    suspend fun save(choice: EffectChoice): Result<Unit>
}
