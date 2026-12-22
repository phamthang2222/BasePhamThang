package com.phamthang.base.ui.feature.theme.detail

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.R
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.launcher.repository.HomeLayoutRepository
import com.phamthang.launcher.theme.ThemeCatalogRepository
import com.phamthang.launcher.theme.WidgetCatalogItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface WidgetDetailUiState {
    data object Loading : WidgetDetailUiState
    data object Error : WidgetDetailUiState
    data class Content(
        val widget: WidgetCatalogItem,
        val isApplying: Boolean = false,
    ) : WidgetDetailUiState
}

sealed interface WidgetDetailEvent {
    data class ShowMessage(@StringRes val messageRes: Int) : WidgetDetailEvent
    data object AppliedAndFinish : WidgetDetailEvent
}

@HiltViewModel
class WidgetDetailVM @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: ThemeCatalogRepository,
    private val homeLayoutRepository: HomeLayoutRepository,
) : ViewModel() {

    private val widgetId: String? = savedStateHandle.get<String>(ThemeNavArgs.EXTRA_ITEM_ID)

    private val _uiState = MutableStateFlow<WidgetDetailUiState>(WidgetDetailUiState.Loading)
    val uiState: StateFlow<WidgetDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<WidgetDetailEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<WidgetDetailEvent> = _events.asSharedFlow()

    init {
        loadWidget()
    }

    private fun loadWidget() {
        val id = widgetId
        if (id.isNullOrBlank()) {
            _uiState.value = WidgetDetailUiState.Error
            return
        }
        viewModelScope.launch {
            val widget = catalogRepository.getWidgetById(id).getOrNull()
            _uiState.value = if (widget != null) {
                WidgetDetailUiState.Content(widget = widget)
            } else {
                WidgetDetailUiState.Error
            }
        }
    }

    fun applyWidget() {
        val current = _uiState.value as? WidgetDetailUiState.Content ?: return
        if (current.isApplying) return

        _uiState.value = current.copy(isApplying = true)
        viewModelScope.launch {
            homeLayoutRepository.addWidget(
                kind = current.widget.kind,
                size = current.widget.size,
                page = DEFAULT_WIDGET_PAGE,
            ).onSuccess {
                _events.tryEmit(WidgetDetailEvent.AppliedAndFinish)
            }.onFailure {
                _uiState.value = current.copy(isApplying = false)
                _events.tryEmit(WidgetDetailEvent.ShowMessage(R.string.theme_apply_failed))
            }
        }
    }

    private companion object {
        const val DEFAULT_WIDGET_PAGE = 0
    }
}
