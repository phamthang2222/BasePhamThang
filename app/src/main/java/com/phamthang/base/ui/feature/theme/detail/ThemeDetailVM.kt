package com.phamthang.base.ui.feature.theme.detail

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.R
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.detail.adapter.IconPreviewItem
import com.phamthang.launcher.repository.HomeLayoutRepository
import com.phamthang.launcher.theme.IconPackItem
import com.phamthang.launcher.theme.IconSlot
import com.phamthang.launcher.theme.LauncherThemeRepository
import com.phamthang.launcher.theme.ThemeCatalogRepository
import com.phamthang.launcher.theme.ThemeItem
import com.phamthang.launcher.theme.WallpaperItem
import com.phamthang.launcher.theme.WidgetCatalogItem
import com.phamthang.launcher.wallpaper.LauncherWallpaperRepository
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

enum class ThemeWizardStep {
    OVERVIEW,
    ICONS,
    WIDGET,
    WALLPAPER,
}

enum class ThemeApplyAction {
    NONE,
    ICONS,
    WALLPAPER,
}

sealed interface ThemeDetailUiState {
    data object Loading : ThemeDetailUiState
    data object Error : ThemeDetailUiState
    data class Content(
        val theme: ThemeItem,
        val iconPack: IconPackItem?,
        val wallpaper: WallpaperItem?,
        val widgets: List<WidgetCatalogItem>,
        val icons: List<IconPreviewItem>,
        val step: ThemeWizardStep = ThemeWizardStep.OVERVIEW,
        val iconsApplied: Boolean = false,
        val appliedWidgetIds: Set<String> = emptySet(),
        val wallpaperApplied: Boolean = false,
        val applyingAction: ThemeApplyAction = ThemeApplyAction.NONE,
        val applyingWidgetIds: Set<String> = emptySet(),
    ) : ThemeDetailUiState {
        val hasAnyApplied: Boolean
            get() = iconsApplied || appliedWidgetIds.isNotEmpty() || wallpaperApplied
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
    private val wallpaperRepository: LauncherWallpaperRepository,
    private val homeLayoutRepository: HomeLayoutRepository,
) : ViewModel() {

    private val themeId: String? = savedStateHandle.get<String>(ThemeNavArgs.EXTRA_ITEM_ID)

    private val _uiState = MutableStateFlow<ThemeDetailUiState>(ThemeDetailUiState.Loading)
    val uiState: StateFlow<ThemeDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ThemeDetailEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<ThemeDetailEvent> = _events.asSharedFlow()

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
            val theme = catalogRepository.getThemeById(id).getOrNull()
            if (theme == null) {
                _uiState.value = ThemeDetailUiState.Error
                return@launch
            }
            val iconPack = catalogRepository.getIconPackById(theme.iconPackId).getOrNull()
            val wallpaper = catalogRepository.getWallpaperById(theme.wallpaperId).getOrNull()
            val widgets = theme.widgetIds.mapNotNull { widgetId ->
                catalogRepository.getWidgetById(widgetId).getOrNull()
            }
            val icons = iconPack?.let { pack ->
                IconSlot.entries.mapNotNull { slot ->
                    pack.iconAssets[slot]?.let { path -> IconPreviewItem(slot, path) }
                }
            }.orEmpty()

            _uiState.value = ThemeDetailUiState.Content(
                theme = theme,
                iconPack = iconPack,
                wallpaper = wallpaper,
                widgets = widgets,
                icons = icons,
            )
        }
    }

    fun onPrimaryAction(screenWidth: Int, screenHeight: Int) {
        val current = _uiState.value as? ThemeDetailUiState.Content ?: return
        if (current.applyingAction != ThemeApplyAction.NONE) return

        when (current.step) {
            ThemeWizardStep.OVERVIEW -> moveToStep(ThemeWizardStep.ICONS)
            ThemeWizardStep.ICONS -> applyIcons(current)
            ThemeWizardStep.WIDGET -> moveToStep(ThemeWizardStep.WALLPAPER)
            ThemeWizardStep.WALLPAPER -> applyWallpaperAndFinish(current, screenWidth, screenHeight)
        }
    }

    fun onSkip() {
        val current = _uiState.value as? ThemeDetailUiState.Content ?: return
        if (current.applyingAction != ThemeApplyAction.NONE) return

        when (current.step) {
            ThemeWizardStep.OVERVIEW -> Unit
            ThemeWizardStep.ICONS -> moveToStep(ThemeWizardStep.WIDGET)
            ThemeWizardStep.WIDGET -> moveToStep(ThemeWizardStep.WALLPAPER)
            ThemeWizardStep.WALLPAPER -> {
                if (current.iconsApplied && current.wallpaperApplied) {
                    viewModelScope.launch {
                        themeRepository.setActiveThemeId(current.theme.id)
                        _events.tryEmit(ThemeDetailEvent.FinishWithResult(applied = true))
                    }
                } else {
                    _events.tryEmit(ThemeDetailEvent.FinishWithResult(applied = current.hasAnyApplied))
                }
            }
        }
    }

    fun selectStep(step: ThemeWizardStep) {
        val current = _uiState.value as? ThemeDetailUiState.Content ?: return
        if (current.applyingAction != ThemeApplyAction.NONE) return
        moveToStep(step)
    }

    /** Returns true if navigated back within the wizard, false if caller should finish activity. */
    fun handleBack(): Boolean {
        val current = _uiState.value as? ThemeDetailUiState.Content ?: return false
        return when (current.step) {
            ThemeWizardStep.OVERVIEW -> false
            ThemeWizardStep.ICONS -> {
                moveToStep(ThemeWizardStep.OVERVIEW)
                true
            }
            ThemeWizardStep.WIDGET -> {
                moveToStep(ThemeWizardStep.ICONS)
                true
            }
            ThemeWizardStep.WALLPAPER -> {
                moveToStep(ThemeWizardStep.WIDGET)
                true
            }
        }
    }

    fun applyWidget(widget: WidgetCatalogItem) {
        val current = _uiState.value as? ThemeDetailUiState.Content ?: return
        if (widget.id in current.applyingWidgetIds || widget.id in current.appliedWidgetIds) return

        updateContent { it.copy(applyingWidgetIds = it.applyingWidgetIds + widget.id) }
        viewModelScope.launch {
            homeLayoutRepository.addWidget(
                kind = widget.kind,
                size = widget.size,
                page = DEFAULT_WIDGET_PAGE,
            ).onSuccess {
                updateContent {
                    it.copy(
                        appliedWidgetIds = it.appliedWidgetIds + widget.id,
                        applyingWidgetIds = it.applyingWidgetIds - widget.id,
                    )
                }
                _events.tryEmit(ThemeDetailEvent.ShowMessage(R.string.theme_applied))
            }.onFailure {
                updateContent { it.copy(applyingWidgetIds = it.applyingWidgetIds - widget.id) }
                _events.tryEmit(ThemeDetailEvent.ShowMessage(R.string.theme_apply_failed))
            }
        }
    }

    private fun applyIcons(current: ThemeDetailUiState.Content) {
        val packId = current.iconPack?.id ?: current.theme.iconPackId
        updateContent { it.copy(applyingAction = ThemeApplyAction.ICONS) }
        viewModelScope.launch {
            themeRepository.applyIconPack(packId)
                .onSuccess {
                    updateContent {
                        it.copy(
                            iconsApplied = true,
                            applyingAction = ThemeApplyAction.NONE,
                            step = ThemeWizardStep.WIDGET,
                        )
                    }
                    _events.tryEmit(ThemeDetailEvent.ShowMessage(R.string.theme_applied))
                }
                .onFailure {
                    updateContent { it.copy(applyingAction = ThemeApplyAction.NONE) }
                    _events.tryEmit(ThemeDetailEvent.ShowMessage(R.string.theme_apply_failed))
                }
        }
    }

    private fun applyWallpaperAndFinish(
        current: ThemeDetailUiState.Content,
        screenWidth: Int,
        screenHeight: Int,
    ) {
        val wallpaper = current.wallpaper
        if (wallpaper == null) {
            _events.tryEmit(ThemeDetailEvent.FinishWithResult(applied = current.hasAnyApplied))
            return
        }

        updateContent { it.copy(applyingAction = ThemeApplyAction.WALLPAPER) }
        viewModelScope.launch {
            wallpaperRepository.applyAsset(
                assetPath = wallpaper.assetPath,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                alsoLockScreen = true,
            ).onSuccess {
                themeRepository.setActiveWallpaperId(wallpaper.id)
                if (current.iconsApplied) {
                    themeRepository.setActiveThemeId(current.theme.id)
                }
                updateContent {
                    it.copy(
                        wallpaperApplied = true,
                        applyingAction = ThemeApplyAction.NONE,
                    )
                }
                _events.tryEmit(ThemeDetailEvent.FinishWithResult(applied = true))
            }.onFailure {
                updateContent { it.copy(applyingAction = ThemeApplyAction.NONE) }
                _events.tryEmit(ThemeDetailEvent.ShowMessage(R.string.theme_apply_failed))
            }
        }
    }

    private fun moveToStep(step: ThemeWizardStep) {
        updateContent { it.copy(step = step) }
    }

    private fun updateContent(transform: (ThemeDetailUiState.Content) -> ThemeDetailUiState.Content) {
        _uiState.update { state ->
            if (state is ThemeDetailUiState.Content) transform(state) else state
        }
    }

    private companion object {
        const val DEFAULT_WIDGET_PAGE = 0
    }
}
