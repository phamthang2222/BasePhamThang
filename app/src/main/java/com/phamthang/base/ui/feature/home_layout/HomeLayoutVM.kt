package com.phamthang.base.ui.feature.home_layout

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class HomeLayoutVM @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(HomeLayoutUiState())
    val uiState: StateFlow<HomeLayoutUiState> = _uiState.asStateFlow()

    fun selectGrid(grid: HomeGridOption) {
        _uiState.update { it.copy(selectedGrid = grid) }
    }

    fun toggleHideNavigation() {
        _uiState.update { it.copy(hideNavigation = !it.hideNavigation) }
    }

    fun toggleAutoArrange() {
        _uiState.update { it.copy(autoArrange = !it.autoArrange) }
    }

    fun toggleHideAppName() {
        _uiState.update { it.copy(hideAppName = !it.hideAppName) }
    }

    fun toggleFlexibleTextSize() {
        _uiState.update { it.copy(flexibleTextSize = !it.flexibleTextSize) }
    }

    fun setTextSizePercent(percent: Int) {
        val clamped = percent.coerceIn(MIN_TEXT_SIZE_PERCENT, MAX_TEXT_SIZE_PERCENT)
        _uiState.update { it.copy(textSizePercent = clamped) }
    }

    companion object {
        const val MIN_TEXT_SIZE_PERCENT = 80
        const val MAX_TEXT_SIZE_PERCENT = 120
        const val TEXT_SIZE_STEP = 10
    }
}
