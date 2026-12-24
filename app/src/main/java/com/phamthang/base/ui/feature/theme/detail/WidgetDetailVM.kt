package com.phamthang.base.ui.feature.theme.detail

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.R
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.applyErrorRes
import com.phamthang.base.ui.feature.theme.detail.adapter.WidgetPreviewItem
import com.phamthang.base.ui.feature.theme.detail.adapter.toWidgetPreviews
import com.phamthang.base.ui.feature.theme.widgetKinds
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

sealed interface WidgetDetailUiState {
    data object Loading : WidgetDetailUiState
    data object Error : WidgetDetailUiState
    data class Content(
        val theme: ThemeItem,
        val widgets: List<WidgetPreviewItem>,
        /** Phần trăm đã tải khi đang áp dụng; null là không áp dụng. */
        val applyProgress: Int? = null,
    ) : WidgetDetailUiState
}

sealed interface WidgetDetailEvent {
    data class ShowMessage(@StringRes val messageRes: Int) : WidgetDetailEvent
    data object AppliedAndFinish : WidgetDetailEvent
}

/** Xem trước và áp dụng cả bộ widget của một theme cho các widget đang có trên Home. */
@HiltViewModel
class WidgetDetailVM @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: ThemeCatalogRepository,
    private val applyRepository: ThemeApplyRepository,
) : ViewModel() {

    private val themeId: String? = savedStateHandle.get<String>(ThemeNavArgs.EXTRA_THEME_ID)

    private val _uiState = MutableStateFlow<WidgetDetailUiState>(WidgetDetailUiState.Loading)
    val uiState: StateFlow<WidgetDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<WidgetDetailEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<WidgetDetailEvent> = _events.asSharedFlow()

    private var applyJob: Job? = null

    init {
        loadWidgetSet()
    }

    private fun loadWidgetSet() {
        val id = themeId
        if (id.isNullOrBlank()) {
            _uiState.value = WidgetDetailUiState.Error
            return
        }
        viewModelScope.launch {
            val theme = catalogRepository.getTheme(id).getOrNull()
            _uiState.value = if (theme?.widgetSet != null) {
                WidgetDetailUiState.Content(theme = theme, widgets = theme.toWidgetPreviews())
            } else {
                WidgetDetailUiState.Error
            }
        }
    }

    /** Tải ảnh nền rồi đổi giao diện mọi widget trên Home mà theme có. */
    fun applyWidgets() {
        val current = _uiState.value as? WidgetDetailUiState.Content ?: return
        if (current.applyProgress != null) return

        setProgress(0)
        applyJob = viewModelScope.launch {
            applyRepository.applyWidgets(current.theme, current.theme.widgetKinds, onProgress = ::setProgress)
                .onSuccess { count ->
                    _events.tryEmit(
                        if (count > 0) {
                            WidgetDetailEvent.AppliedAndFinish
                        } else {
                            WidgetDetailEvent.ShowMessage(R.string.theme_no_widget_on_home)
                        },
                    )
                }
                .onFailure { _events.tryEmit(WidgetDetailEvent.ShowMessage(it.applyErrorRes)) }
            setProgress(null)
        }
    }

    /** Dừng tải; widget trên Home giữ nguyên. */
    fun cancelApply() {
        applyJob?.cancel()
        setProgress(null)
    }

    private fun setProgress(progress: Int?) = _uiState.update { state ->
        if (state is WidgetDetailUiState.Content) state.copy(applyProgress = progress) else state
    }
}
