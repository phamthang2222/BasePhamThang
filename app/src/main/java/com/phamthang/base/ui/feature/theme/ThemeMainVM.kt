package com.phamthang.base.ui.feature.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.theme.AppliedThemeState
import com.phamthang.launcher.theme.IconPackItem
import com.phamthang.launcher.theme.LauncherThemeRepository
import com.phamthang.launcher.theme.ThemeCatalogRepository
import com.phamthang.launcher.theme.ThemeCategory
import com.phamthang.launcher.theme.ThemeItem
import com.phamthang.launcher.theme.WallpaperItem
import com.phamthang.launcher.theme.WidgetCatalogItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ThemeMainVM @Inject constructor(
    private val catalogRepository: ThemeCatalogRepository,
    private val themeRepository: LauncherThemeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ThemeMainUiState())
    val uiState: StateFlow<ThemeMainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ThemeMainEvent>()
    val events: SharedFlow<ThemeMainEvent> = _events.asSharedFlow()

    private var selectedTab: ThemeTab = ThemeTab.THEME
    private val selectedCategories = mutableMapOf(
        ThemeTab.THEME to ThemeCategory.ALL,
        ThemeTab.ICONS to ThemeCategory.ALL,
        ThemeTab.WALLPAPER to ThemeCategory.ALL,
        ThemeTab.WIDGETS to ThemeCategory.ALL
    )

    private var themes: List<ThemeItem>? = null
    private var iconPacks: List<IconPackItem>? = null
    private var wallpapers: List<WallpaperItem>? = null
    private var widgets: List<WidgetCatalogItem>? = null
    private val tabErrors = mutableSetOf<ThemeTab>()
    private val tabLoading = mutableSetOf<ThemeTab>()

    private var appliedState: AppliedThemeState = themeRepository.state.value

    init {
        viewModelScope.launch {
            themeRepository.state.collect { state ->
                appliedState = state
                emitUiState()
            }
        }
        loadTab(ThemeTab.THEME)
    }

    fun selectTab(tab: ThemeTab) {
        if (selectedTab == tab) return
        selectedTab = tab
        if (!hasDataFor(tab) && tab !in tabLoading) {
            loadTab(tab)
        } else {
            emitUiState()
        }
    }

    fun selectCategory(category: ThemeCategory) {
        if (selectedCategories[selectedTab] == category) return
        selectedCategories[selectedTab] = category
        emitUiState()
    }

    fun retryCurrentTab() {
        loadTab(selectedTab, force = true)
    }

    fun resetIcons() {
        if (_uiState.value.isResettingIcons) return
        _uiState.value = _uiState.value.copy(isResettingIcons = true)
        viewModelScope.launch {
            val result = themeRepository.resetIconPack()
            _uiState.value = _uiState.value.copy(isResettingIcons = false)
            if (result.isSuccess) {
                _events.emit(ThemeMainEvent.IconsResetSuccess)
            } else {
                _events.emit(ThemeMainEvent.ActionFailed)
            }
        }
    }

    private fun hasDataFor(tab: ThemeTab): Boolean = when (tab) {
        ThemeTab.THEME -> themes != null
        ThemeTab.ICONS -> iconPacks != null
        ThemeTab.WALLPAPER -> wallpapers != null
        ThemeTab.WIDGETS -> widgets != null
    }

    private fun loadTab(tab: ThemeTab, force: Boolean = false) {
        if (!force && (hasDataFor(tab) || tab in tabLoading)) return
        tabErrors.remove(tab)
        tabLoading.add(tab)
        emitUiState()

        viewModelScope.launch {
            when (tab) {
                ThemeTab.THEME -> catalogRepository.getThemes()
                    .onSuccess { themes = it }
                    .onFailure { tabErrors.add(tab) }

                ThemeTab.ICONS -> catalogRepository.getIconPacks()
                    .onSuccess { iconPacks = it }
                    .onFailure { tabErrors.add(tab) }

                ThemeTab.WALLPAPER -> catalogRepository.getWallpapers()
                    .onSuccess { wallpapers = it }
                    .onFailure { tabErrors.add(tab) }

                ThemeTab.WIDGETS -> catalogRepository.getWidgets()
                    .onSuccess { widgets = it }
                    .onFailure { tabErrors.add(tab) }
            }
            tabLoading.remove(tab)
            emitUiState()
        }
    }

    private fun emitUiState() {
        val categories = when (selectedTab) {
            ThemeTab.THEME -> ThemeCategory.THEME_CATEGORIES
            ThemeTab.ICONS -> ThemeCategory.ICON_CATEGORIES
            ThemeTab.WALLPAPER -> ThemeCategory.WALLPAPER_CATEGORIES
            ThemeTab.WIDGETS -> ThemeCategory.WIDGET_CATEGORIES
        }
        val activeCategory = selectedCategories[selectedTab] ?: ThemeCategory.ALL
        val contentState = buildContentState(selectedTab, activeCategory)

        _uiState.value = _uiState.value.copy(
            selectedTab = selectedTab,
            categories = categories,
            selectedCategory = activeCategory,
            contentState = contentState,
            showResetIconAction = selectedTab == ThemeTab.ICONS
        )
    }

    private fun buildContentState(tab: ThemeTab, category: ThemeCategory): ThemeContentState {
        if (tab in tabLoading) return ThemeContentState.Loading
        if (tab in tabErrors) return ThemeContentState.Error

        val entries: List<ThemeGridEntry> = when (tab) {
            ThemeTab.THEME -> {
                val list = themes ?: return ThemeContentState.Loading
                filterByCategory(list, category) { it.categoryId }.map { item ->
                    ThemeGridEntry.Theme(
                        item = item,
                        isInUse = item.id == appliedState.activeThemeId
                    )
                }
            }

            ThemeTab.ICONS -> {
                val list = iconPacks ?: return ThemeContentState.Loading
                filterByCategory(list, category) { it.categoryId }.map { item ->
                    ThemeGridEntry.IconPack(
                        item = item,
                        isInUse = item.id == appliedState.activeIconPackId
                    )
                }
            }

            ThemeTab.WALLPAPER -> {
                val list = wallpapers ?: return ThemeContentState.Loading
                filterByCategory(list, category) { it.categoryId }.map { item ->
                    ThemeGridEntry.Wallpaper(
                        item = item,
                        isInUse = item.id == appliedState.activeWallpaperId
                    )
                }
            }

            ThemeTab.WIDGETS -> {
                val list = widgets ?: return ThemeContentState.Loading
                filterByCategory(list, category) { it.categoryId }.map { item ->
                    ThemeGridEntry.Widget(item = item)
                }
            }
        }

        return if (entries.isEmpty()) ThemeContentState.Empty else ThemeContentState.Content(entries)
    }

    private inline fun <T> filterByCategory(
        items: List<T>,
        category: ThemeCategory,
        categoryIdSelector: (T) -> String
    ): List<T> {
        if (category == ThemeCategory.ALL) return items
        return items.filter { categoryIdSelector(it) == category.id }
    }
}
