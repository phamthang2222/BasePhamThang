package com.phamthang.base.ui.feature.theme.detail

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.R
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.detail.adapter.IconPreviewItem
import com.phamthang.launcher.theme.IconPackItem
import com.phamthang.launcher.theme.IconSlot
import com.phamthang.launcher.theme.LauncherThemeRepository
import com.phamthang.launcher.theme.ThemeCatalogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface IconPackDetailUiState {
    data object Loading : IconPackDetailUiState
    data object Error : IconPackDetailUiState
    data class Content(
        val pack: IconPackItem,
        val icons: List<IconPreviewItem>,
        val isApplying: Boolean = false,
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
    private val themeRepository: LauncherThemeRepository,
) : ViewModel() {

    private val packId: String? = savedStateHandle.get<String>(ThemeNavArgs.EXTRA_ITEM_ID)

    private val _uiState = MutableStateFlow<IconPackDetailUiState>(IconPackDetailUiState.Loading)
    val uiState: StateFlow<IconPackDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<IconPackDetailEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<IconPackDetailEvent> = _events.asSharedFlow()

    init {
        loadPack()
    }

    private fun loadPack() {
        val id = packId
        if (id.isNullOrBlank()) {
            _uiState.value = IconPackDetailUiState.Error
            return
        }
        viewModelScope.launch {
            val pack = catalogRepository.getIconPackById(id).getOrNull()
            if (pack == null) {
                _uiState.value = IconPackDetailUiState.Error
                return@launch
            }
            val items = IconSlot.entries.mapNotNull { slot ->
                pack.iconAssets[slot]?.let { path -> IconPreviewItem(slot, path) }
            }
            _uiState.value = IconPackDetailUiState.Content(pack = pack, icons = items)
        }
    }

    fun applyIconPack() {
        val current = _uiState.value as? IconPackDetailUiState.Content ?: return
        if (current.isApplying) return

        _uiState.value = current.copy(isApplying = true)
        viewModelScope.launch {
            themeRepository.applyIconPack(current.pack.id)
                .onSuccess {
                    _events.tryEmit(IconPackDetailEvent.AppliedAndFinish)
                }
                .onFailure {
                    _uiState.value = current.copy(isApplying = false)
                    _events.tryEmit(IconPackDetailEvent.ShowMessage(R.string.theme_apply_failed))
                }
        }
    }
}
