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

/** Reads and updates the active Home [PageTransition] stored in [LauncherSettingsRepository]. */
@HiltViewModel
class PageTransitionVM @Inject constructor(
    private val settingsRepository: LauncherSettingsRepository
) : ViewModel() {

    /** Currently selected transition, or null before the initial read completes. */
    val uiState: StateFlow<PageTransition?> = settingsRepository.settings
        .map { it.transition }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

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
