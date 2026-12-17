package com.phamthang.base.ui.feature.dressup

import com.phamthang.base.model.Outfit

data class DressUpUiState(
    val avatarAssetPath: String,
    val outfits: List<Outfit>,
    val selectedOutfitId: String?
)
