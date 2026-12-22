package com.phamthang.base.ui.feature.theme.detail

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.R
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.launcher.theme.LauncherThemeRepository
import com.phamthang.launcher.theme.ThemeCatalogRepository
import com.phamthang.launcher.theme.WallpaperItem
import com.phamthang.launcher.wallpaper.LauncherWallpaperRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface WallpaperDetailUiState {
    data object Loading : WallpaperDetailUiState
    data object Error : WallpaperDetailUiState
    data class Content(
        val wallpaper: WallpaperItem,
        val isApplying: Boolean = false,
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
    private val wallpaperRepository: LauncherWallpaperRepository,
    private val themeRepository: LauncherThemeRepository,
) : ViewModel() {

    private val wallpaperId: String? = savedStateHandle.get<String>(ThemeNavArgs.EXTRA_ITEM_ID)

    private val _uiState = MutableStateFlow<WallpaperDetailUiState>(WallpaperDetailUiState.Loading)
    val uiState: StateFlow<WallpaperDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<WallpaperDetailEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<WallpaperDetailEvent> = _events.asSharedFlow()

    init {
        loadWallpaper()
    }

    private fun loadWallpaper() {
        val id = wallpaperId
        if (id.isNullOrBlank()) {
            _uiState.value = WallpaperDetailUiState.Error
            return
        }
        viewModelScope.launch {
            val wallpaper = catalogRepository.getWallpaperById(id).getOrNull()
            _uiState.value = if (wallpaper != null) {
                WallpaperDetailUiState.Content(wallpaper = wallpaper)
            } else {
                WallpaperDetailUiState.Error
            }
        }
    }

    fun applyWallpaper(screenWidth: Int, screenHeight: Int) {
        val current = _uiState.value as? WallpaperDetailUiState.Content ?: return
        if (current.isApplying) return

        _uiState.value = current.copy(isApplying = true)
        viewModelScope.launch {
            val applyResult = wallpaperRepository.applyAsset(
                assetPath = current.wallpaper.assetPath,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                alsoLockScreen = true,
            )
            applyResult.onSuccess {
                themeRepository.setActiveWallpaperId(current.wallpaper.id)
                _events.tryEmit(WallpaperDetailEvent.AppliedAndFinish)
            }.onFailure {
                _uiState.value = current.copy(isApplying = false)
                _events.tryEmit(WallpaperDetailEvent.ShowMessage(R.string.theme_apply_failed))
            }
        }
    }
}
