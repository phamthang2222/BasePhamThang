package com.phamthang.base.ui.feature.page_transition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.domain.model.home.PageTransition
import com.phamthang.launcher.domain.repository.LauncherSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface PageTransitionUiState {
    data object Loading : PageTransitionUiState
    data class Ready(val selected: PageTransition) : PageTransitionUiState
}

/** Reads and updates the active Home [PageTransition] stored in [LauncherSettingsRepository]. */
@HiltViewModel
class PageTransitionVM @Inject constructor(
    private val settingsRepository: LauncherSettingsRepository
) : ViewModel() {

    /** Currently selected transition, or [PageTransitionUiState.Loading] before the initial read completes. */
    val uiState: StateFlow<PageTransitionUiState> = settingsRepository.settings
        .map { it.transition }
        .distinctUntilChanged()
        .map<PageTransition, PageTransitionUiState> { PageTransitionUiState.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PageTransitionUiState.Loading)

    private val _saveFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits when persisting a newly selected transition fails. */
    val saveFailed: SharedFlow<Unit> = _saveFailed.asSharedFlow()

    fun selectTransition(transition: PageTransition) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(transition = transition) }
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }
}
