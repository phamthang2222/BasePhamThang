package com.phamthang.base.repository

import com.phamthang.base.R
import com.phamthang.base.model.Outfit
import javax.inject.Inject

/**
 * Catalog tĩnh cho bản demo. Khi làm thật có thể thay bằng Room / Retrofit
 * (tải GLB từ server, cache vào filesDir) mà không phải sửa ViewModel hay UI.
 */
class OutfitRepositoryImpl @Inject constructor() : OutfitRepository {

    override fun getAvatarAssetPath(): String = AVATAR_ASSET

    override fun getOutfits(): List<Outfit> = listOf(
        Outfit(id = ID_TSHIRT, nameRes = R.string.outfit_tshirt, assetPath = "models/outfit_tshirt.glb"),
        Outfit(id = ID_SATIN_SUIT, nameRes = R.string.outfit_satin_suit, assetPath = "models/outfit_satin_suit.glb")
    )

    companion object {
        const val AVATAR_ASSET = "models/avatar.glb"
        const val ID_TSHIRT = "tshirt"
        const val ID_SATIN_SUIT = "satin_suit"
    }
}
