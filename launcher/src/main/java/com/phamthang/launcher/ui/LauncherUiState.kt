package com.phamthang.launcher.ui

import androidx.annotation.StringRes
import com.phamthang.launcher.model.GridItem
import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.model.LibraryGroup
import com.phamthang.launcher.model.PageTransition

/** App đã đặt trên lưới trang Home. */
data class PlacedApp(val item: GridItem, val app: LauncherApp)

data class LauncherUiState(
    val isLoading: Boolean = true,
    val apps: Map<String, LauncherApp> = emptyMap(),
    val sortedApps: List<LauncherApp> = emptyList(),
    val layout: HomeLayout = HomeLayout(),
    val isEditMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    /** App mới cài, chưa mở lần nào: hiện chấm xanh trước tên. */
    val newAppKeys: Set<String> = emptySet(),
    /** Các box của Thư viện ứng dụng (Gợi ý, Gần đây, rồi theo danh mục). */
    val libraryGroups: List<LibraryGroup<LauncherApp>> = emptyList(),
    /** Hiệu ứng khi vuốt giữa các trang Home. */
    val pageTransition: PageTransition = PageTransition.DEFAULT,
) {
    val pages: List<List<PlacedApp>>
        get() = layout.pages.map { page -> page.mapNotNull { item -> apps[item.key]?.let { PlacedApp(item, it) } } }

    val dock: List<LauncherApp>
        get() = layout.dock.mapNotNull { apps[it] }
}

sealed interface LauncherEvent {
    data class ShowMessage(@StringRes val messageRes: Int) : LauncherEvent

    /** Vừa đổi hình nền launcher: làm lại ảnh nền mờ cho kính. */
    data object WallpaperChanged : LauncherEvent
}
