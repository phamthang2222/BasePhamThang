package com.phamthang.base.ui.feature.theme.detail

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.R
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.applyErrorRes
import com.phamthang.base.ui.feature.theme.detail.adapter.IconPreviewItem
import com.phamthang.base.ui.feature.theme.detail.adapter.WidgetPreviewItem
import com.phamthang.base.ui.feature.theme.detail.adapter.toIconPreviews
import com.phamthang.base.ui.feature.theme.detail.adapter.toWidgetPreviews
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.domain.repository.ThemeCatalogRepository
import com.phamthang.launcher.domain.repository.ThemeApplyRepository
import com.phamthang.launcher.domain.model.theme.ThemeItem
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

enum class ThemeWizardStep {
    OVERVIEW,
    ICONS,
    WIDGET,
    WALLPAPER,
}

sealed interface ThemeDetailUiState {
    data object Loading : ThemeDetailUiState
    data object Error : ThemeDetailUiState
    data class Content(
        val theme: ThemeItem,
        val icons: List<IconPreviewItem>,
        val widgets: List<WidgetPreviewItem>,
        val step: ThemeWizardStep = ThemeWizardStep.OVERVIEW,
        val iconsApplied: Boolean = false,
        val wallpaperApplied: Boolean = false,
        val widgetsApplied: Boolean = false,
        /** Phần trăm đã tải khi đang áp dụng một phần; null là không áp dụng gì. */
        val applyProgress: Int? = null,
    ) : ThemeDetailUiState {
        val hasAnyApplied: Boolean
            get() = iconsApplied || wallpaperApplied || widgetsApplied

        /** Các bước của theme này; theme thiếu phần nào thì bỏ bước đó. */
        val steps: List<ThemeWizardStep>
            get() = listOfNotNull(
                ThemeWizardStep.OVERVIEW,
                ThemeWizardStep.ICONS.takeIf { icons.isNotEmpty() },
                ThemeWizardStep.WIDGET.takeIf { widgets.isNotEmpty() },
                ThemeWizardStep.WALLPAPER.takeIf { theme.wallpaper != null },
            )
    }
}

sealed interface ThemeDetailEvent {
    data class ShowMessage(@StringRes val messageRes: Int) : ThemeDetailEvent
    data class FinishWithResult(val applied: Boolean) : ThemeDetailEvent
}

@HiltViewModel
class ThemeDetailVM @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: ThemeCatalogRepository,
    private val themeRepository: LauncherThemeRepository,
    private val applyRepository: ThemeApplyRepository,
) : ViewModel() {

    private val themeId: String? = savedStateHandle.get<String>(ThemeNavArgs.EXTRA_THEME_ID)

    private val _uiState = MutableStateFlow<ThemeDetailUiState>(ThemeDetailUiState.Loading)
    val uiState: StateFlow<ThemeDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ThemeDetailEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<ThemeDetailEvent> = _events.asSharedFlow()

    private var applyJob: Job? = null

    init {
        loadTheme()
    }

    private fun loadTheme() {
        val id = themeId
        if (id.isNullOrBlank()) {
            _uiState.value = ThemeDetailUiState.Error
            return
        }
        viewModelScope.launch {
            val theme = catalogRepository.getTheme(id).getOrNull()
            _uiState.value = if (theme != null) {
                ThemeDetailUiState.Content(
                    theme = theme,
                    icons = theme.toIconPreviews(),
                    widgets = theme.toWidgetPreviews(),
                )
            } else {
                ThemeDetailUiState.Error
            }
        }
    }

    fun onPrimaryAction(screenWidth: Int, screenHeight: Int) {
        val current = _uiState.value as? ThemeDetailUiState.Content ?: return
        if (current.applyProgress != null) return

        when (current.step) {
            ThemeWizardStep.ICONS -> applyIcons(current)
            ThemeWizardStep.WALLPAPER -> applyWallpaperAndFinish(current, screenWidth, screenHeight)
            ThemeWizardStep.OVERVIEW -> moveToNextStep(current)
            // Bước Widget có nút Apply riêng trong từng ô.
            ThemeWizardStep.WIDGET -> Unit
        }
    }

    fun onSkip() {
        val current = _uiState.value as? ThemeDetailUiState.Content ?: return
        if (current.applyProgress != null) return
        if (current.step != ThemeWizardStep.OVERVIEW) moveToNextStep(current)
    }

    fun selectStep(step: ThemeWizardStep) {
        val current = _uiState.value as? ThemeDetailUiState.Content ?: return
        if (current.applyProgress != null) return
        if (step in current.steps) moveToStep(step)
    }

    /** Returns true if navigated back within the wizard, false if caller should finish activity. */
    fun handleBack(): Boolean {
        val current = _uiState.value as? ThemeDetailUiState.Content ?: return false
        val previous = current.steps.getOrNull(current.steps.indexOf(current.step) - 1) ?: return false
        moveToStep(previous)
        return true
    }

    /** Sang bước kế tiếp mà theme có; đang ở bước cuối thì đóng màn. */
    private fun moveToNextStep(current: ThemeDetailUiState.Content) {
        val next = current.steps.getOrNull(current.steps.indexOf(current.step) + 1)
        if (next != null) moveToStep(next) else finish(current)
    }

    /** Đóng màn khi bỏ qua bước cuối; đã áp dụng đủ icon và hình nền thì ghi nhận cả theme đang dùng. */
    private fun finish(current: ThemeDetailUiState.Content) {
        viewModelScope.launch {
            if (current.iconsApplied && current.wallpaperApplied) {
                themeRepository.setActiveThemeId(current.theme.id)
            }
            _events.tryEmit(ThemeDetailEvent.FinishWithResult(applied = current.hasAnyApplied))
        }
    }

    /** Áp dụng xong thì sang bước kế tiếp. */
    private fun applyIcons(current: ThemeDetailUiState.Content) = launchApply {
        applyRepository.applyIcons(current.theme, onProgress = ::setProgress).onSuccess {
            updateContent { it.copy(iconsApplied = true, applyProgress = null) }
            (_uiState.value as? ThemeDetailUiState.Content)?.let(::moveToNextStep)
            _events.tryEmit(ThemeDetailEvent.ShowMessage(R.string.theme_applied))
        }
    }

    /** Đổi giao diện các widget thuộc [kinds] đang có trên Home; ở lại bước này để chọn tiếp ô khác. */
    fun applyWidgets(kinds: List<WidgetKind>) {
        val current = _uiState.value as? ThemeDetailUiState.Content ?: return
        if (current.applyProgress != null) return
        launchApply {
            applyRepository.applyWidgets(current.theme, kinds.toSet(), onProgress = ::setProgress).onSuccess { count ->
                if (count > 0) updateContent { it.copy(widgetsApplied = true) }
                val messageRes = if (count > 0) R.string.theme_applied else R.string.theme_no_widget_on_home
                _events.tryEmit(ThemeDetailEvent.ShowMessage(messageRes))
            }
        }
    }

    private fun applyWallpaperAndFinish(
        current: ThemeDetailUiState.Content,
        screenWidth: Int,
        screenHeight: Int,
    ) = launchApply {
        // Đủ icon và hình nền là đang dùng cả theme, nên widget thêm sau này cũng theo theme.
        if (current.iconsApplied && current.theme.widgetSet != null) {
            applyRepository.useForNewWidgets(current.theme, onProgress = ::setProgress)
                .onFailure { return@launchApply Result.failure<Unit>(it) }
        }
        applyRepository.applyWallpaper(current.theme, screenWidth, screenHeight, onProgress = ::setProgress).onSuccess {
            if (current.iconsApplied) themeRepository.setActiveThemeId(current.theme.id)
            updateContent { it.copy(wallpaperApplied = true) }
            _events.tryEmit(ThemeDetailEvent.FinishWithResult(applied = true))
        }
    }

    /** Hiện tiến độ trong lúc [block] tải và áp dụng; lỗi thì báo và giữ nguyên bước đang mở. */
    private fun launchApply(block: suspend () -> Result<*>) {
        setProgress(0)
        applyJob = viewModelScope.launch {
            block().onFailure { _events.tryEmit(ThemeDetailEvent.ShowMessage(it.applyErrorRes)) }
            setProgress(null)
        }
    }

    /** Dừng tải; phần đang áp dụng dở giữ nguyên như trước. */
    fun cancelApply() {
        applyJob?.cancel()
        setProgress(null)
    }

    private fun setProgress(progress: Int?) = updateContent { it.copy(applyProgress = progress) }

    private fun moveToStep(step: ThemeWizardStep) {
        updateContent { it.copy(step = step) }
    }

    private fun updateContent(transform: (ThemeDetailUiState.Content) -> ThemeDetailUiState.Content) {
        _uiState.update { state ->
            if (state is ThemeDetailUiState.Content) transform(state) else state
        }
    }
}
