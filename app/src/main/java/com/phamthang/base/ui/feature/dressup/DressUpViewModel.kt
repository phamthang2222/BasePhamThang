package com.phamthang.base.ui.feature.dressup

import androidx.lifecycle.ViewModel
import com.phamthang.base.repository.OutfitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class DressUpViewModel @Inject constructor(
    outfitRepository: OutfitRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        outfitRepository.getOutfits().let { outfits ->
            DressUpUiState(
                avatarAssetPath = outfitRepository.getAvatarAssetPath(),
                outfits = outfits,
                selectedOutfitId = outfits.firstOrNull()?.id
            )
        }
    )
    val uiState: StateFlow<DressUpUiState> = _uiState.asStateFlow()

    fun selectOutfit(outfitId: String) {
        _uiState.update { it.copy(selectedOutfitId = outfitId) }
    }
}
