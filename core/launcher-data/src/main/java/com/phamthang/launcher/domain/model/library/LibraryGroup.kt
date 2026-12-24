package com.phamthang.launcher.domain.model.library

/** Các nhóm (box) trong Thư viện ứng dụng, theo đúng thứ tự hiển thị. */
enum class LibraryCategory {
    SUGGESTIONS,
    RECENT,
    SOCIAL,
    PRODUCTIVITY,
    IMAGE,
    VIDEO,
    AUDIO,
    GAMES,
    NEWS,
    MAPS,
    ACCESSIBILITY,
    OTHER,
}

/** Một box trong Thư viện: tên nhóm + danh sách app (app có thể nằm ở nhiều box, giống iOS). */
data class LibraryGroup<T>(
    val category: LibraryCategory,
    val apps: List<T>,
    val customFolderId: String? = null,
    val customTitle: String? = null,
)
