package com.phamthang.launcher.domain.logic

import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.library.FolderNameValidation
import com.phamthang.launcher.domain.model.library.parseCustomFolderId
import com.phamthang.launcher.domain.model.library.LibraryCategory
import com.phamthang.launcher.domain.model.library.LibraryGroup

/**
 * Chia app vào các box của Thư viện ứng dụng (thuần Kotlin để unit test được).
 *
 * Thứ tự: Gợi ý (app mở nhiều nhất) → Đã thêm gần đây (theo ngày cài) → thư mục tuỳ chỉnh → các nhóm danh mục.
 * Một app vẫn nằm trong box danh mục/thư mục của nó dù đã có trong Gợi ý hay Gần đây, giống iOS.
 * Nhóm trống thì không có box.
 */
object LibraryGrouper {

    /** Số app tối đa trong box Gợi ý và Đã thêm gần đây. */
    const val SPECIAL_GROUP_LIMIT = 8

    /**
     * @param apps danh sách app theo thứ tự muốn hiện trong mỗi box (thường là theo tên).
     * @param launchCounts số lần mở theo key.
     * @param fallbackSuggestionKeys bù vào Gợi ý khi chưa đủ app có lượt mở (ví dụ app trên Dock, trang đầu).
     * @param customFolders danh sách thư mục tuỳ chỉnh theo thứ tự hiển thị.
     * @param appFolderOverrides map từ key app sang tên [LibraryCategory] hoặc `"custom:<folderId>"`.
     */
    fun <T> group(
        apps: List<T>,
        keyOf: (T) -> String,
        categoryOf: (T) -> Int,
        installTimeOf: (T) -> Long,
        launchCounts: Map<String, Int>,
        fallbackSuggestionKeys: List<String> = emptyList(),
        customFolders: List<CustomLibraryFolder> = emptyList(),
        appFolderOverrides: Map<String, String> = emptyMap(),
    ): List<LibraryGroup<T>> {
        if (apps.isEmpty()) return emptyList()
        val byKey = apps.associateBy(keyOf)
        val result = mutableListOf<LibraryGroup<T>>()

        val suggestions = suggestions(apps, keyOf, launchCounts, fallbackSuggestionKeys.mapNotNull { byKey[it] })
        if (suggestions.isNotEmpty()) result += LibraryGroup(LibraryCategory.SUGGESTIONS, suggestions)

        val recent = apps
            .filter { installTimeOf(it) > 0L }
            .sortedByDescending(installTimeOf)
            .take(SPECIAL_GROUP_LIMIT)
        if (recent.isNotEmpty()) result += LibraryGroup(LibraryCategory.RECENT, recent)

        val customFoldersById = customFolders.associateBy { it.id }
        val customBuckets = LinkedHashMap<String, MutableList<T>>()
        val builtInBuckets = sortedMapOf<LibraryCategory, MutableList<T>>(compareBy { it.ordinal })

        apps.forEach { app ->
            val overrideRef = appFolderOverrides[keyOf(app)]
            val customId = overrideRef?.let(::parseCustomFolderId)
            if (customId != null && customId in customFoldersById) {
                customBuckets.getOrPut(customId) { mutableListOf() }.add(app)
                return@forEach
            }
            val builtIn = overrideRef?.let(FolderNameValidation::builtInCategoryOf)
                ?: categoryFor(categoryOf(app))
            builtInBuckets.getOrPut(builtIn) { mutableListOf() }.add(app)
        }

        customFolders.forEach { folder ->
            val folderApps = customBuckets[folder.id]
            if (!folderApps.isNullOrEmpty()) {
                result += LibraryGroup(
                    category = LibraryCategory.OTHER,
                    apps = folderApps,
                    customFolderId = folder.id,
                    customTitle = folder.name,
                )
            }
        }

        builtInBuckets.forEach { (category, list) ->
            result += LibraryGroup(category, list)
        }
        return result
    }

    private fun <T> suggestions(
        apps: List<T>,
        keyOf: (T) -> String,
        launchCounts: Map<String, Int>,
        fallback: List<T>,
    ): List<T> {
        val used = apps
            .filter { (launchCounts[keyOf(it)] ?: 0) > 0 }
            .sortedByDescending { launchCounts[keyOf(it)] ?: 0 }
        return (used + fallback).distinctBy(keyOf).take(SPECIAL_GROUP_LIMIT)
    }

    /** Đổi ApplicationInfo.CATEGORY_* sang nhóm. Viết số để chạy được trong unit test thuần JVM. */
    fun categoryFor(appCategory: Int): LibraryCategory = when (appCategory) {
        CATEGORY_GAME -> LibraryCategory.GAMES
        CATEGORY_AUDIO -> LibraryCategory.AUDIO
        CATEGORY_VIDEO -> LibraryCategory.VIDEO
        CATEGORY_IMAGE -> LibraryCategory.IMAGE
        CATEGORY_SOCIAL -> LibraryCategory.SOCIAL
        CATEGORY_NEWS -> LibraryCategory.NEWS
        CATEGORY_MAPS -> LibraryCategory.MAPS
        CATEGORY_PRODUCTIVITY -> LibraryCategory.PRODUCTIVITY
        CATEGORY_ACCESSIBILITY -> LibraryCategory.ACCESSIBILITY
        else -> LibraryCategory.OTHER
    }

    // Giá trị của ApplicationInfo.CATEGORY_*.
    private const val CATEGORY_GAME = 0
    private const val CATEGORY_AUDIO = 1
    private const val CATEGORY_VIDEO = 2
    private const val CATEGORY_IMAGE = 3
    private const val CATEGORY_SOCIAL = 4
    private const val CATEGORY_NEWS = 5
    private const val CATEGORY_MAPS = 6
    private const val CATEGORY_PRODUCTIVITY = 7
    private const val CATEGORY_ACCESSIBILITY = 8
}
