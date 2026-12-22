package com.phamthang.launcher.ui

import androidx.annotation.StringRes
import com.phamthang.launcher.model.CalendarState
import com.phamthang.launcher.model.GridItem
import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.model.HomeWidget
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.model.LibraryGroup
import com.phamthang.launcher.model.PageTransition
import com.phamthang.launcher.model.WeatherPlace
import com.phamthang.launcher.model.WeatherState
import com.phamthang.launcher.model.WidgetKind

/** App đã đặt trên lưới trang Home. */
data class PlacedApp(val item: GridItem, val app: LauncherApp)

/** Widget đã đặt trên lưới trang Home. */
data class PlacedWidget(val item: GridItem, val widget: HomeWidget)

/** Nội dung một trang Home: app và widget. */
data class HomePage(val apps: List<PlacedApp>, val widgets: List<PlacedWidget>)

/** Kết quả tìm thành phố cho widget Thời tiết. */
data class PlaceSearchState(
    val query: String = "",
    val isLoading: Boolean = false,
    val results: List<WeatherPlace> = emptyList(),
    val failed: Boolean = false,
)

/** Toàn bộ trạng thái của màn Home. [LauncherViewModel] tạo ra, [LauncherActivity] chỉ việc vẽ theo. */
data class LauncherUiState(
    val isLoading: Boolean = true,
    /** App đã cài, tra theo key. */
    val apps: Map<String, LauncherApp> = emptyMap(),
    /** Cùng các app đó, sắp theo tên. */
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
    /** Dữ liệu cho widget Thời tiết và Lịch. */
    val weather: WeatherState = WeatherState(),
    val calendar: CalendarState = CalendarState(),
    val placeSearch: PlaceSearchState = PlaceSearchState(),
) {
    /** App trên từng trang, theo bố cục (bỏ qua key của app đã gỡ và của widget). */
    val pages: List<List<PlacedApp>>
        get() = layout.pages.map { page -> page.mapNotNull { item -> apps[item.key]?.let { PlacedApp(item, it) } } }

    /** Các trang Home gồm cả widget, dùng để vẽ lưới. */
    val homePages: List<HomePage>
        get() = layout.pages.mapIndexed { index, page ->
            HomePage(
                apps = pages.getOrNull(index).orEmpty(),
                widgets = page.mapNotNull { item -> HomeWidget.parse(item.key)?.let { PlacedWidget(item, it) } },
            )
        }

    /** App trên Dock theo thứ tự. */
    val dock: List<LauncherApp>
        get() = layout.dock.mapNotNull { apps[it] }

    /** Trên màn Home có widget loại [kind] không; không có thì khỏi tải dữ liệu cho nó. */
    fun hasWidget(kind: WidgetKind): Boolean =
        layout.pages.any { page -> page.any { HomeWidget.parse(it.key)?.kind == kind } }
}

/** Việc chỉ làm một lần (không nằm trong state, để không lặp lại khi xoay màn hình). */
sealed interface LauncherEvent {
    /** Hiện thông báo ngắn. */
    data class ShowMessage(@StringRes val messageRes: Int) : LauncherEvent

    /** Vừa đổi hình nền launcher: làm lại ảnh nền mờ cho kính. */
    data object WallpaperChanged : LauncherEvent
}
