package com.phamthang.base.ui.default_ui.wallpaper

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.wallpaper.LauncherWallpaperRepository
import com.phamthang.launcher.wallpaper.WallpaperPreset
import com.phamthang.launcher.wallpaper.WallpaperPresets
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SetWallpaperUiState(
    val presets: List<WallpaperPreset> = WallpaperPresets.ALL,
    val selectedIndex: Int = 0,
    val isApplying: Boolean = false,
)

sealed interface SetWallpaperEvent {
    data object Applied : SetWallpaperEvent
    data object Failed : SetWallpaperEvent
}

@HiltViewModel
class SetWallpaperViewModel @Inject constructor(
    private val wallpaperRepository: LauncherWallpaperRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SetWallpaperUiState())
    val uiState: StateFlow<SetWallpaperUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SetWallpaperEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<SetWallpaperEvent> = _events.asSharedFlow()

    fun select(index: Int) {
        _uiState.update { state ->
            if (index !in state.presets.indices) state else state.copy(selectedIndex = index)
        }
    }

    /** Đặt hình nền đang chọn cho cả Màn hình chính và màn khóa. */
    fun apply(screenWidth: Int, screenHeight: Int) {
        val state = _uiState.value
        val preset = state.presets.getOrNull(state.selectedIndex) ?: return
        if (state.isApplying || screenWidth <= 0 || screenHeight <= 0) return
        _uiState.update { it.copy(isApplying = true) }
        viewModelScope.launch {
            val result = wallpaperRepository.applyPreset(preset, screenWidth, screenHeight, alsoLockScreen = true)
            _uiState.update { it.copy(isApplying = false) }
            _events.emit(if (result.isSuccess) SetWallpaperEvent.Applied else SetWallpaperEvent.Failed)
        }
    }
}
