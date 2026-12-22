package com.phamthang.launcher.ui

import androidx.annotation.StringRes
import com.phamthang.launcher.R
import com.phamthang.launcher.model.LibraryCategory
import com.phamthang.launcher.model.PageTransition

// Tên hiển thị của các kiểu dữ liệu. Để ở tầng ui vì model không nên biết tới R.string.

/** Tên hiệu ứng chuyển trang trong bảng chọn. */
@get:StringRes
val PageTransition.nameRes: Int
    get() = when (this) {
        PageTransition.SLIDE -> R.string.launcher_transition_slide
        PageTransition.CUBE -> R.string.launcher_transition_cube
        PageTransition.DEPTH -> R.string.launcher_transition_depth
        PageTransition.ZOOM -> R.string.launcher_transition_zoom
        PageTransition.STACK -> R.string.launcher_transition_stack
    }

/** Tên nhóm hiện dưới mỗi box của Thư viện ứng dụng. */
@get:StringRes
val LibraryCategory.titleRes: Int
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
