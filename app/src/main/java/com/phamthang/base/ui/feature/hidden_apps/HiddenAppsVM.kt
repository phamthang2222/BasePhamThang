package com.phamthang.base.ui.feature.hidden_apps

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.HiddenAppsRepository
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

sealed interface HiddenAppsUiState {
    data object Loading : HiddenAppsUiState
    data class Ready(val apps: List<LauncherApp>) : HiddenAppsUiState
}

/**
 * Danh sách app đang ẩn và việc hiện lại chúng. Dùng chung [HiddenAppsRepository] với launcher:
 * hiện lại ở đây thì màn Home (đang chạy ngầm) có lại app đó ngay.
 */
@HiltViewModel
class HiddenAppsVM @Inject constructor(
    appRepository: AppRepository,
    private val hiddenAppsRepository: HiddenAppsRepository,
    // Lấy icon qua ViewModel: Activity có @Inject kèm kiểu ViewBinding sinh tự động thì Hilt (KSP) báo lỗi khi build.
    private val iconProvider: IconProvider
) : ViewModel() {

    /** Các app đang ẩn mà vẫn còn cài trên máy, sắp theo tên; [HiddenAppsUiState.Loading] khi chưa đọc xong. */
    val uiState: StateFlow<HiddenAppsUiState> =
        combine<List<LauncherApp>, Set<String>, HiddenAppsUiState>(
            appRepository.observeApps(),
            hiddenAppsRepository.hiddenKeys
        ) { apps, hidden ->
            HiddenAppsUiState.Ready(apps.filter { it.key in hidden })
        }.stateIn(viewModelScope, SharingStarted.Eagerly, HiddenAppsUiState.Loading)

    private val _saveFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Phát ra khi không hiện lại được app vừa bấm. */
    val saveFailed: SharedFlow<Unit> = _saveFailed.asSharedFlow()

    /** Icon đã có sẵn trong bộ nhớ; null nếu chưa tải. */
    fun cachedIcon(app: LauncherApp): Bitmap? = iconProvider.getCached(app.key)

    /** Tải icon của [app] ở luồng nền. */
    suspend fun loadIcon(app: LauncherApp): Bitmap = iconProvider.load(app)

    /** Hiện lại app trên màn Home và trong Thư viện. */
    fun unhide(app: LauncherApp) {
        viewModelScope.launch {
            hiddenAppsRepository.unhide(app.key).onFailure { _saveFailed.tryEmit(Unit) }
        }
    }
}
