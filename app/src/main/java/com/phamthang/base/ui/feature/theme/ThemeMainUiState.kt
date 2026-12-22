package com.phamthang.base.ui.feature.theme

import com.phamthang.launcher.theme.IconPackItem
import com.phamthang.launcher.theme.ThemeCategory
import com.phamthang.launcher.theme.ThemeItem
import com.phamthang.launcher.theme.WallpaperItem
import com.phamthang.launcher.theme.WidgetCatalogItem

enum class ThemeTab {
    THEME,
    ICONS,
    WALLPAPER,
    WIDGETS
}

sealed interface ThemeGridEntry {
    val stableId: String

    data class Theme(val item: ThemeItem, val isInUse: Boolean) : ThemeGridEntry {
        override val stableId: String = "theme_${item.id}"
    }

    data class IconPack(val item: IconPackItem, val isInUse: Boolean) : ThemeGridEntry {
        override val stableId: String = "icon_${item.id}"
    }

    data class Wallpaper(val item: WallpaperItem, val isInUse: Boolean) : ThemeGridEntry {
        override val stableId: String = "wallpaper_${item.id}"
    }

    data class Widget(val item: WidgetCatalogItem) : ThemeGridEntry {
        override val stableId: String = "widget_${item.id}"
    }
}

sealed interface ThemeContentState {
    data object Loading : ThemeContentState
    data class Content(val items: List<ThemeGridEntry>) : ThemeContentState
    data object Empty : ThemeContentState
    data object Error : ThemeContentState
}

data class ThemeMainUiState(
    val selectedTab: ThemeTab = ThemeTab.THEME,
    val categories: List<ThemeCategory> = ThemeCategory.THEME_CATEGORIES,
    val selectedCategory: ThemeCategory = ThemeCategory.ALL,
    val contentState: ThemeContentState = ThemeContentState.Loading,
    val showResetIconAction: Boolean = false,
    val isResettingIcons: Boolean = false,
)

sealed interface ThemeMainEvent {
    data object IconsResetSuccess : ThemeMainEvent
    data object ActionFailed : ThemeMainEvent
}
