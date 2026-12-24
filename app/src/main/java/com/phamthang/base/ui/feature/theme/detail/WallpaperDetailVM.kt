package com.phamthang.base.ui.feature.theme.detail

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.R
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.applyErrorRes
import com.phamthang.launcher.domain.repository.ThemeCatalogRepository
import com.phamthang.launcher.domain.repository.ThemeApplyRepository
import com.phamthang.launcher.domain.model.theme.ThemeItem
import com.phamthang.launcher.domain.model.theme.WallpaperItem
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

sealed interface WallpaperDetailUiState {
    data object Loading : WallpaperDetailUiState
    data object Error : WallpaperDetailUiState
    data class Content(
        val theme: ThemeItem,
        val wallpaper: WallpaperItem,
        /** Phần trăm đã tải khi đang áp dụng; null là không áp dụng. */
        val applyProgress: Int? = null,
    ) : WallpaperDetailUiState
}

sealed interface WallpaperDetailEvent {
    data class ShowMessage(@StringRes val messageRes: Int) : WallpaperDetailEvent
    data object AppliedAndFinish : WallpaperDetailEvent
}

@HiltViewModel
class WallpaperDetailVM @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: ThemeCatalogRepository,
    private val applyRepository: ThemeApplyRepository,
) : ViewModel() {

    private val themeId: String? = savedStateHandle.get<String>(ThemeNavArgs.EXTRA_THEME_ID)

    private val _uiState = MutableStateFlow<WallpaperDetailUiState>(WallpaperDetailUiState.Loading)
    val uiState: StateFlow<WallpaperDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<WallpaperDetailEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<WallpaperDetailEvent> = _events.asSharedFlow()

    private var applyJob: Job? = null

    init {
        loadWallpaper()
    }

    private fun loadWallpaper() {
        val id = themeId
        if (id.isNullOrBlank()) {
            _uiState.value = WallpaperDetailUiState.Error
            return
        }
        viewModelScope.launch {
            val theme = catalogRepository.getTheme(id).getOrNull()
            val wallpaper = theme?.wallpaper
            _uiState.value = if (theme != null && wallpaper != null) {
                WallpaperDetailUiState.Content(theme = theme, wallpaper = wallpaper)
            } else {
                WallpaperDetailUiState.Error
            }
        }
    }

    /** Tải hình nền về máy rồi đặt cho màn Home và màn khoá. */
    fun applyWallpaper(screenWidth: Int, screenHeight: Int) {
        val current = _uiState.value as? WallpaperDetailUiState.Content ?: return
        if (current.applyProgress != null) return

        setProgress(0)
        applyJob = viewModelScope.launch {
            applyRepository.applyWallpaper(current.theme, screenWidth, screenHeight, onProgress = ::setProgress)
                .onSuccess { _events.tryEmit(WallpaperDetailEvent.AppliedAndFinish) }
                .onFailure { _events.tryEmit(WallpaperDetailEvent.ShowMessage(it.applyErrorRes)) }
            setProgress(null)
        }
    }

    /** Dừng tải; hình nền hiện tại giữ nguyên. */
    fun cancelApply() {
        applyJob?.cancel()
        setProgress(null)
    }

    private fun setProgress(progress: Int?) = _uiState.update { state ->
        if (state is WallpaperDetailUiState.Content) state.copy(applyProgress = progress) else state
    }
}
