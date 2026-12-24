package com.phamthang.base.ui.default_ui.setup

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.platform.preload.LauncherPreloader
import com.phamthang.launcher.domain.repository.LauncherWallpaperRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SetupUiState(
    /** Hình nền vừa đặt ở màn trước; null thì dùng nền tối mặc định. */
    val background: Bitmap? = null,
    /** Launcher đã chuẩn bị xong (và chữ "Hello" đã chạy đủ lâu): hiện nút "Trải nghiệm ngay". */
    val isReady: Boolean = false,
)

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val preloader: LauncherPreloader,
    private val wallpaperRepository: LauncherWallpaperRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SetupUiState())
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    private var started = false

    /** Gọi một lần khi biết kích thước màn hình: đọc hình nền và chuẩn bị Launcher ở nền. */
    fun start(screenWidth: Int, screenHeight: Int) {
        if (started || screenWidth <= 0 || screenHeight <= 0) return
        started = true
        viewModelScope.launch {
            val background = wallpaperRepository.loadCurrent(maxOf(screenWidth, screenHeight))
            _uiState.update { it.copy(background = background) }
        }
        viewModelScope.launch {
            val minDuration = async { delay(MIN_HELLO_MS) }
            // Lỗi chuẩn bị không chặn người dùng: Launcher vẫn tự tải lại khi mở.
            preloader.prepare(screenWidth, screenHeight)
            minDuration.await()
            _uiState.update { it.copy(isReady = true) }
        }
    }

    private companion object {
        /** Để chữ "Hello" kịp viết xong (khoảng 2,5 giây) trước khi nút xuất hiện. */
        const val MIN_HELLO_MS = 3_000L
    }
}
