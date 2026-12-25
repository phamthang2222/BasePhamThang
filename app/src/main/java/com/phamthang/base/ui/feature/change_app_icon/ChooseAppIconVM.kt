package com.phamthang.base.ui.feature.change_app_icon

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.R
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.CustomAppIconRepository
import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.model.theme.IconChoice
import com.phamthang.launcher.domain.logic.IconChoices
import com.phamthang.launcher.platform.icon.IconPackAppMatcher
import com.phamthang.launcher.domain.repository.ThemeCatalogRepository
import com.phamthang.launcher.domain.model.theme.ThemeDownloadException
import com.phamthang.launcher.common.DefaultDispatcher
import com.phamthang.launcher.platform.icon.IconProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Một ô trong lưới chọn icon. */
sealed interface IconOption {

    /** Bỏ icon tự chọn, quay về [icon] mặc định. Chỉ có khi app đang dùng icon tự chọn. */
    data class Default(val icon: Bitmap) : IconOption

    /** Icon lấy từ một theme. */
    data class Themed(val choice: IconChoice) : IconOption
}

data class ChooseAppIconUiState(
    val appLabel: String = "",
    val currentIcon: Bitmap? = null,
    val options: List<IconOption> = emptyList(),
    val selected: IconOption? = null,
    val isLoading: Boolean = true,
    /** Không lấy được theme từ server: chỉ có icon của theme có sẵn, cho phép thử lại. */
    val isCatalogMissing: Boolean = false,
    /** Phần trăm đã tải khi đang áp dụng; null là không áp dụng. */
    val applyProgress: Int? = null,
)

sealed interface ChooseAppIconEvent {
    data class ShowMessage(@StringRes val messageRes: Int) : ChooseAppIconEvent
    data object Applied : ChooseAppIconEvent

    /** App vừa bị gỡ hoặc màn được mở mà không có app. */
    data object AppNotFound : ChooseAppIconEvent
}

/** Gom icon của mọi theme cho một app, và đổi icon của app đó. */
@HiltViewModel
class ChooseAppIconVM @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val appRepository: AppRepository,
    private val catalogRepository: ThemeCatalogRepository,
    private val customAppIconRepository: CustomAppIconRepository,
    private val iconPackAppMatcher: IconPackAppMatcher,
    private val iconProvider: IconProvider,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val appKey: String = savedStateHandle.get<String>(ChooseAppIconActivity.EXTRA_APP_KEY).orEmpty()

    private val _uiState = MutableStateFlow(ChooseAppIconUiState())
    val uiState: StateFlow<ChooseAppIconUiState> = _uiState.asStateFlow()

    // Channel giữ sự kiện tới khi màn hình lắng nghe, và mỗi sự kiện chỉ được xử lý một lần.
    private val _events = Channel<ChooseAppIconEvent>(Channel.BUFFERED)
    val events: Flow<ChooseAppIconEvent> = _events.receiveAsFlow()

    private var app: LauncherApp? = null
    private var applyJob: Job? = null

    init {
        viewModelScope.launch {
            val found = appRepository.observeApps().first().firstOrNull { it.key == appKey }
            if (found == null) {
                _events.send(ChooseAppIconEvent.AppNotFound)
                return@launch
            }
            app = found
            _uiState.update { it.copy(appLabel = found.label) }
            _uiState.update { it.copy(currentIcon = iconProvider.load(found)) }
            loadOptions(found)
        }
    }

    /** Tải lại danh mục theme sau khi mất mạng. */
    fun retry() {
        val current = app ?: return
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch { loadOptions(current) }
    }

    private suspend fun loadOptions(app: LauncherApp) {
        val catalog = catalogRepository.getCatalog().getOrNull()
        val options = withContext(defaultDispatcher) {
            val slot = iconPackAppMatcher.match(app)
            IconChoices.of(catalog?.themes ?: listOf(BundledTheme.item), slot).map(IconOption::Themed)
        }
        customAppIconRepository.awaitLoaded()
        val default = if (app.key in customAppIconRepository.customIcons.value) {
            listOf(IconOption.Default(iconProvider.loadDefault(app)))
        } else {
            emptyList()
        }
        _uiState.update {
            it.copy(options = default + options, isLoading = false, isCatalogMissing = catalog == null)
        }
    }

    fun select(option: IconOption) = _uiState.update {
        if (it.applyProgress != null) it else it.copy(selected = option)
    }

    /** Đổi icon của app sang ô đang chọn. Tải ảnh xong mới đổi, lỗi thì icon cũ giữ nguyên. */
    fun apply() {
        val state = _uiState.value
        val option = state.selected ?: return
        if (state.applyProgress != null) return
        setProgress(0)
        applyJob = viewModelScope.launch {
            val result = when (option) {
                is IconOption.Default -> customAppIconRepository.reset(appKey)
                is IconOption.Themed -> customAppIconRepository.setIcon(appKey, option.choice, ::setProgress)
            }
            setProgress(null)
            _events.send(
                result.fold(
                    onSuccess = { ChooseAppIconEvent.Applied },
                    onFailure = { ChooseAppIconEvent.ShowMessage(errorMessageOf(it)) },
                )
            )
        }
    }

    /** Dừng tải; icon của app giữ nguyên. */
    fun cancelApply() {
        applyJob?.cancel()
        setProgress(null)
    }

    /** Phân biệt lỗi tải ảnh với lỗi khác để người dùng biết kiểm tra mạng. */
    @StringRes
    private fun errorMessageOf(error: Throwable): Int =
        if (error is ThemeDownloadException) R.string.change_app_icon_download_failed else R.string.theme_apply_failed

    private fun setProgress(progress: Int?) = _uiState.update { it.copy(applyProgress = progress) }
}
