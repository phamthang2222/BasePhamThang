package com.phamthang.base.repository

import com.phamthang.base.model.outfit.DressUpCharacter
import com.phamthang.base.model.outfit.DressUpCharacterSpec

interface DressUpRepository {
    /** Loads a dress-up character (skeleton, item catalog, thumbnails). Cached per character. */
    suspend fun loadCharacter(spec: DressUpCharacterSpec): Result<DressUpCharacter>
}
