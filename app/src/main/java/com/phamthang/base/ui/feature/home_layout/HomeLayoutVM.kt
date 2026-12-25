package com.phamthang.base.ui.feature.home_layout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.domain.repository.HomeLayoutRepository
import com.phamthang.launcher.domain.repository.LauncherSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Đọc và đổi các tuỳ chọn của màn Home. Tuỳ chọn nằm trong [LauncherSettingsRepository] dùng chung với launcher:
 * đổi ở đây thì màn Home áp dụng ngay, và đổi lưới ở màn Home thì màn này cũng hiện đúng.
 */
@HiltViewModel
class HomeLayoutVM @Inject constructor(
    private val settingsRepository: LauncherSettingsRepository,
    private val layoutRepository: HomeLayoutRepository
) : ViewModel() {

    /** Tuỳ chọn đang dùng; [HomeLayoutUiState.Loading] khi chưa đọc xong. */
    val uiState: StateFlow<HomeLayoutUiState> = settingsRepository.settings
        .map<LauncherSettings, HomeLayoutUiState> { it.toUiState() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, HomeLayoutUiState.Loading)

    private val _saveFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Phát ra khi không lưu được lựa chọn vừa rồi. */
    val saveFailed: SharedFlow<Unit> = _saveFailed.asSharedFlow()

    /** Đổi lưới; các icon trên màn Home được xếp lại theo lưới mới. */
    fun selectGrid(grid: HomeGridOption) = save { layoutRepository.changeGrid(grid.gridSize) }

    /** Bật / tắt ẩn thanh điều hướng ở màn Home. */
    fun toggleHideNavigation() = updateSettings { it.copy(hideNavigation = !it.hideNavigation) }

    /** Bật / tắt tự dồn icon vào ô trống trong từng trang. */
    fun toggleAutoArrange() = updateSettings { it.copy(autoArrange = !it.autoArrange) }

    /** Bật / tắt ẩn tên app trên các trang Home. */
    fun toggleHideAppName() = updateSettings { it.copy(hideAppName = !it.hideAppName) }

    /** Bật / tắt cỡ chữ tự co theo lưới; tắt thì dùng cỡ chọn trên thanh kéo. */
    fun toggleFlexibleTextSize() = updateSettings { it.copy(flexibleTextSize = !it.flexibleTextSize) }

    /** Đặt cỡ chữ tên app, tính theo % cỡ chuẩn. */
    fun setTextSizePercent(percent: Int) {
        val clamped = percent.coerceIn(MIN_TEXT_SIZE_PERCENT, MAX_TEXT_SIZE_PERCENT)
        updateSettings { it.copy(textSizePercent = clamped) }
    }

    private fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) =
        save { settingsRepository.update(transform) }

    /** Chạy một lần lưu, lỗi thì báo cho màn hình. */
    private fun save(action: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            action().onFailure { _saveFailed.tryEmit(Unit) }
        }
    }

    companion object {
        const val MIN_TEXT_SIZE_PERCENT = LauncherSettings.MIN_TEXT_SIZE_PERCENT
        const val MAX_TEXT_SIZE_PERCENT = LauncherSettings.MAX_TEXT_SIZE_PERCENT
        const val TEXT_SIZE_STEP = 10
    }
}
