package com.phamthang.launcher.presentation.common

import androidx.annotation.StringRes
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.library.LibraryCategory
import com.phamthang.launcher.domain.model.home.PageTransition
import com.phamthang.launcher.domain.model.wallpaper.WallpaperPreset

// Tên hiển thị của các kiểu dữ liệu. Để ở tầng ui vì model không nên biết tới R.string.

/** Tên hiệu ứng chuyển trang trong bảng chọn. */
@get:StringRes
internal val PageTransition.nameRes: Int
    get() = when (this) {
        PageTransition.DEFAULT -> R.string.launcher_transition_default
        PageTransition.FLIP -> R.string.launcher_transition_flip
        PageTransition.ZOOM_IN -> R.string.launcher_transition_zoom_in
        PageTransition.FADE -> R.string.launcher_transition_fade
    }

/** Tên nhóm hiện dưới mỗi box của Thư viện ứng dụng. */
@get:StringRes
internal val LibraryCategory.titleRes: Int
    get() = when (this) {
        LibraryCategory.SUGGESTIONS -> R.string.launcher_suggestions
        LibraryCategory.RECENT -> R.string.launcher_library_recent
        LibraryCategory.SOCIAL -> R.string.launcher_category_social
        LibraryCategory.PRODUCTIVITY -> R.string.launcher_category_productivity
        LibraryCategory.IMAGE -> R.string.launcher_category_image
        LibraryCategory.VIDEO -> R.string.launcher_category_video
        LibraryCategory.AUDIO -> R.string.launcher_category_audio
        LibraryCategory.GAMES -> R.string.launcher_category_games
        LibraryCategory.NEWS -> R.string.launcher_category_news
        LibraryCategory.MAPS -> R.string.launcher_category_maps
        LibraryCategory.ACCESSIBILITY -> R.string.launcher_category_accessibility
        LibraryCategory.OTHER -> R.string.launcher_category_other
    }

/** Tên hình nền có sẵn trong bảng chọn. */
@get:StringRes
internal val WallpaperPreset.nameRes: Int
    get() = when (id) {
        "dusk" -> R.string.launcher_wallpaper_dusk
        "ocean" -> R.string.launcher_wallpaper_ocean
        "sunset" -> R.string.launcher_wallpaper_sunset
        "forest" -> R.string.launcher_wallpaper_forest
        "blossom" -> R.string.launcher_wallpaper_blossom
        "graphite" -> R.string.launcher_wallpaper_graphite
        else -> R.string.launcher_wallpaper_dusk
    }
