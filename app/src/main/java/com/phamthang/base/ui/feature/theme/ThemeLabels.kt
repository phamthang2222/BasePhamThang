package com.phamthang.base.ui.feature.theme

import androidx.annotation.StringRes
import com.phamthang.base.R
import com.phamthang.launcher.domain.model.theme.ThemeDownloadException

/** Tiêu đề khi tab không có mục nào. */
@get:StringRes
val ThemeTab.emptyTitleRes: Int
    get() = when (this) {
        ThemeTab.THEME -> R.string.theme_empty_themes_title
        ThemeTab.ICONS -> R.string.theme_empty_icons_title
        ThemeTab.WALLPAPER -> R.string.theme_empty_wallpapers_title
        ThemeTab.WIDGETS -> R.string.theme_empty_widgets_title
    }

/** Tiêu đề khi không tải được danh mục từ server. */
@get:StringRes
val ThemeTab.errorTitleRes: Int
    get() = when (this) {
        ThemeTab.THEME -> R.string.theme_error_themes_title
        ThemeTab.ICONS -> R.string.theme_error_icons_title
        ThemeTab.WALLPAPER -> R.string.theme_error_wallpapers_title
        ThemeTab.WIDGETS -> R.string.theme_error_widgets_title
    }

/** Thông báo khi áp dụng thất bại: phân biệt lỗi tải ảnh với lỗi khác để người dùng biết kiểm tra mạng. */
@get:StringRes
val Throwable.applyErrorRes: Int
    get() = if (this is ThemeDownloadException) R.string.theme_download_failed else R.string.theme_apply_failed
