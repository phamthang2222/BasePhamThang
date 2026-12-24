package com.phamthang.base.ui.feature.theme

import com.phamthang.launcher.domain.model.theme.ThemeCategory
import com.phamthang.launcher.domain.model.theme.ThemeItem

enum class ThemeTab {
    THEME,
    ICONS,
    WALLPAPER,
    WIDGETS
}

/** Một ô trong lưới. Mỗi thẻ giữ cả [ThemeItem], tab nào thì hiện phần tương ứng của theme. */
sealed interface ThemeGridEntry {
    val stableId: String

    data class Theme(val theme: ThemeItem, val isInUse: Boolean) : ThemeGridEntry {
        override val stableId: String = "theme_${theme.id}"
    }

    data class IconPack(val theme: ThemeItem, val isInUse: Boolean) : ThemeGridEntry {
        override val stableId: String = "icon_${theme.id}"
    }

    data class Wallpaper(val theme: ThemeItem, val isInUse: Boolean) : ThemeGridEntry {
        override val stableId: String = "wallpaper_${theme.id}"
    }

    data class WidgetSet(val theme: ThemeItem) : ThemeGridEntry {
        override val stableId: String = "widget_${theme.id}"
    }

    /** Báo không tải được từ server, nằm dưới theme có sẵn trong app và chiếm cả hàng. */
    data class LoadError(val tab: ThemeTab) : ThemeGridEntry {
        override val stableId: String = "load_error"
    }
}

sealed interface ThemeContentState {
    data object Loading : ThemeContentState
    data class Content(val items: List<ThemeGridEntry>) : ThemeContentState
    data object Empty : ThemeContentState
    data object Error : ThemeContentState
}

/** [categories] lấy từ server, không gồm "All"; [selectedCategoryId] null nghĩa là đang chọn "All". */
data class ThemeMainUiState(
    val selectedTab: ThemeTab = ThemeTab.THEME,
    val categories: List<ThemeCategory> = emptyList(),
    val selectedCategoryId: String? = null,
    val contentState: ThemeContentState = ThemeContentState.Loading,
    val showResetIconAction: Boolean = false,
    val isResettingIcons: Boolean = false,
)

sealed interface ThemeMainEvent {
    data object IconsResetSuccess : ThemeMainEvent
    data object ActionFailed : ThemeMainEvent
}
