package com.phamthang.base.repository

import com.phamthang.base.model.outfit.DressUpCharacter

interface DressUpRepository {
    /** Loads the dress-up character (skeleton, skin catalog, thumbnails). Cached after first load. */
    suspend fun loadCharacter(): Result<DressUpCharacter>
}
