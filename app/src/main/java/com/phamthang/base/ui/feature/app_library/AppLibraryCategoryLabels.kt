package com.phamthang.base.ui.feature.app_library

import androidx.annotation.StringRes
import com.phamthang.base.R
import com.phamthang.launcher.domain.model.library.LibraryCategory

/** App-scoped display names for App Library categories to avoid leaking :launcher R.string IDs. */
@get:StringRes
val LibraryCategory.appTitleRes: Int
    get() = when (this) {
        LibraryCategory.SUGGESTIONS -> R.string.app_library_category_suggestions
        LibraryCategory.RECENT -> R.string.app_library_category_recent
        LibraryCategory.SOCIAL -> R.string.app_library_category_social
        LibraryCategory.PRODUCTIVITY -> R.string.app_library_category_productivity
        LibraryCategory.IMAGE -> R.string.app_library_category_image
        LibraryCategory.VIDEO -> R.string.app_library_category_video
        LibraryCategory.AUDIO -> R.string.app_library_category_audio
        LibraryCategory.GAMES -> R.string.app_library_category_games
        LibraryCategory.NEWS -> R.string.app_library_category_news
        LibraryCategory.MAPS -> R.string.app_library_category_maps
        LibraryCategory.ACCESSIBILITY -> R.string.app_library_category_accessibility
        LibraryCategory.OTHER -> R.string.app_library_category_other
    }
