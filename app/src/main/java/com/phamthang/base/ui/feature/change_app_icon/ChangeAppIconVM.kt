package com.phamthang.base.ui.feature.change_app_icon

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.CustomAppIconRepository
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.platform.icon.IconProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ChangeAppIconUiState {
    data object Loading : ChangeAppIconUiState
    data class Ready(
        val apps: List<LauncherApp>,
        /** Đổi khi có icon vừa thay, để danh sách gắn lại icon. */
        val iconStyle: IconProvider.IconStyle,
    ) : ChangeAppIconUiState {
        val canReset: Boolean get() = !iconStyle.isOriginal
    }
}

/** Danh sách app để chọn app cần đổi icon, và đặt lại icon gốc cho mọi app. */
@HiltViewModel
class ChangeAppIconVM @Inject constructor(
    appRepository: AppRepository,
    private val customAppIconRepository: CustomAppIconRepository,
    private val themeRepository: LauncherThemeRepository,
    private val iconProvider: IconProvider,
) : ViewModel() {

    val uiState: StateFlow<ChangeAppIconUiState> =
        combine(appRepository.observeApps(), iconProvider.styles) { apps, style ->
            ChangeAppIconUiState.Ready(apps, style)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ChangeAppIconUiState.Loading)

    private val _resetFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val resetFailed: SharedFlow<Unit> = _resetFailed.asSharedFlow()

    fun cachedIcon(app: LauncherApp): Bitmap? = iconProvider.getCached(app.key)

    suspend fun loadIcon(app: LauncherApp): Bitmap = iconProvider.load(app)

    /** Đưa mọi app về icon gốc: bỏ cả icon tự chọn lẫn bộ icon của theme. */
    fun resetAll() {
        viewModelScope.launch {
            customAppIconRepository.resetAll()
                .mapCatching { themeRepository.resetIconPack().getOrThrow() }
                .onFailure { _resetFailed.tryEmit(Unit) }
        }
    }
}
