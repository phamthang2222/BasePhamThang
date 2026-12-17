package com.phamthang.base.repository

import com.phamthang.base.model.Outfit

interface OutfitRepository {
    /** Đường dẫn GLB của avatar (có skeleton + animation). */
    fun getAvatarAssetPath(): String

    /** Danh sách trang phục có thể mặc lên avatar. */
    fun getOutfits(): List<Outfit>
}
