package com.phamthang.base.presentation.home

import androidx.annotation.IdRes
import androidx.lifecycle.ViewModel
import com.phamthang.base.domain.preferences.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class HomeVM @Inject constructor(
    preferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        preferences.increaseCountRatingAppear()
        if (preferences.isFirstOpenApp) preferences.isFirstOpenApp = false
    }

    fun setNavigation(@IdRes destinationId: Int) =
        _uiState.update { it.copy(selectedDestinationId = destinationId) }
}
