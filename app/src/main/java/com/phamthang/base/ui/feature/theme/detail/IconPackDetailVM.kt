package com.phamthang.base.ui.feature.theme.detail

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.R
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.applyErrorRes
import com.phamthang.base.ui.feature.theme.detail.adapter.IconPreviewItem
import com.phamthang.base.ui.feature.theme.detail.adapter.toIconPreviews
import com.phamthang.launcher.domain.repository.ThemeCatalogRepository
import com.phamthang.launcher.domain.repository.ThemeApplyRepository
import com.phamthang.launcher.domain.model.theme.ThemeItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface IconPackDetailUiState {
    data object Loading : IconPackDetailUiState
    data object Error : IconPackDetailUiState
    data class Content(
        val theme: ThemeItem,
        val icons: List<IconPreviewItem>,
        /** Phần trăm đã tải khi đang áp dụng; null là không áp dụng. */
        val applyProgress: Int? = null,
    ) : IconPackDetailUiState
}

sealed interface IconPackDetailEvent {
    data class ShowMessage(@StringRes val messageRes: Int) : IconPackDetailEvent
    data object AppliedAndFinish : IconPackDetailEvent
}

@HiltViewModel
class IconPackDetailVM @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: ThemeCatalogRepository,
    private val applyRepository: ThemeApplyRepository,
) : ViewModel() {

    private val themeId: String? = savedStateHandle.get<String>(ThemeNavArgs.EXTRA_THEME_ID)

    private val _uiState = MutableStateFlow<IconPackDetailUiState>(IconPackDetailUiState.Loading)
    val uiState: StateFlow<IconPackDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<IconPackDetailEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<IconPackDetailEvent> = _events.asSharedFlow()

    private var applyJob: Job? = null

    init {
        loadPack()
    }

    private fun loadPack() {
        val id = themeId
        if (id.isNullOrBlank()) {
            _uiState.value = IconPackDetailUiState.Error
            return
        }
        viewModelScope.launch {
            val theme = catalogRepository.getTheme(id).getOrNull()
            _uiState.value = if (theme?.iconPack != null) {
                IconPackDetailUiState.Content(theme = theme, icons = theme.toIconPreviews())
            } else {
                IconPackDetailUiState.Error
            }
        }
    }

    /** Tải icon của theme về máy, tải đủ rồi mới đổi icon trên Home. */
    fun applyIconPack() {
        val current = _uiState.value as? IconPackDetailUiState.Content ?: return
        if (current.applyProgress != null) return

        setProgress(0)
        applyJob = viewModelScope.launch {
            applyRepository.applyIcons(current.theme, onProgress = ::setProgress)
                .onSuccess { _events.tryEmit(IconPackDetailEvent.AppliedAndFinish) }
                .onFailure { _events.tryEmit(IconPackDetailEvent.ShowMessage(it.applyErrorRes)) }
            setProgress(null)
        }
    }

    /** Dừng tải; icon trên Home giữ nguyên. */
    fun cancelApply() {
        applyJob?.cancel()
        setProgress(null)
    }

    private fun setProgress(progress: Int?) = _uiState.update { state ->
        if (state is IconPackDetailUiState.Content) state.copy(applyProgress = progress) else state
    }
}
