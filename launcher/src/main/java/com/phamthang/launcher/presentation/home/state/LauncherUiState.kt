package com.phamthang.launcher.presentation.home.state

import androidx.annotation.StringRes
import com.phamthang.launcher.domain.model.calendar.CalendarState
import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.domain.model.library.LibraryGroup
import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.domain.model.weather.WeatherState
import com.phamthang.launcher.domain.model.home.WidgetKind

/** App đã đặt trên lưới trang Home. */
internal data class PlacedApp(val item: GridItem, val app: LauncherApp)

/** Widget đã đặt trên lưới trang Home. */
internal data class PlacedWidget(val item: GridItem, val widget: HomeWidget)

/** Nội dung một trang Home: app và widget. */
internal data class HomePage(val apps: List<PlacedApp>, val widgets: List<PlacedWidget>)

/** Kết quả tìm thành phố cho widget Thời tiết. */
internal data class PlaceSearchState(
    val query: String = "",
    val isLoading: Boolean = false,
    val results: List<WeatherPlace> = emptyList(),
    val failed: Boolean = false,
)

/** Toàn bộ trạng thái của màn Home. [LauncherViewModel] tạo ra, [LauncherActivity] chỉ việc vẽ theo. */
internal sealed interface LauncherUiState {
    data object Loading : LauncherUiState

    data class Ready(
        /** App đã cài, tra theo key. */
        val apps: Map<String, LauncherApp> = emptyMap(),
        /** Cùng các app đó, sắp theo tên. */
        val sortedApps: List<LauncherApp> = emptyList(),
        val layout: HomeLayout = HomeLayout(),
        val isEditMode: Boolean = false,
        /** Chế độ chọn nhiều app: mỗi app và widget trên trang Home có một ô chọn. Không bật cùng lúc với [isEditMode]. */
        val isSelectMode: Boolean = false,
        /** Key của các app và widget đã chọn; dùng [selectedOnHome] khi cần xử lý chúng. */
        val selectedKeys: Set<String> = emptySet(),
        /** App mới cài, chưa mở lần nào: hiện chấm xanh trước tên. */
        val newAppKeys: Set<String> = emptySet(),
        /** Số lượng thông báo chưa đọc theo packageName để hiện badge trên icon. */
        val badgeCounts: Map<String, Int> = emptyMap(),
        /** Các box của Thư viện ứng dụng (Gợi ý, Gần đây, rồi theo danh mục). */
        val libraryGroups: List<LibraryGroup<LauncherApp>> = emptyList(),
        /** Tuỳ chọn hiển thị (hiệu ứng, ẩn tên app, cỡ chữ...). Riêng lưới đang vẽ lấy ở [layout]. */
        val settings: LauncherSettings = LauncherSettings(),
        /** Dữ liệu cho widget Thời tiết và Lịch. */
        val weather: WeatherState = WeatherState(),
        val calendar: CalendarState = CalendarState(),
        val placeSearch: PlaceSearchState = PlaceSearchState(),
        /** Tối đa 4 app gợi ý (mở gần đây + bổ sung từ app đã cài) cho widget Gợi ý ứng dụng. */
        val suggestedApps: List<LauncherApp> = emptyList(),
        /** Đường dẫn ảnh cục bộ cho từng widget Ảnh (widgetKey -> filePath). */
        val widgetPhotoUris: Map<String, String> = emptyMap(),
        /** Theme của từng widget trên Home, theo key; widget không có trong map thì dùng giao diện gốc. */
        val widgetThemes: Map<String, HomeWidgetTheme> = emptyMap(),
        /** Trang Home gần nhất đang xem (đồng bộ với SavedStateHandle để khôi phục khi process death). */
        val lastHomePage: Int = 0,
    ) : LauncherUiState {
        /** App trên từng trang, theo bố cục (bỏ qua key của app đã gỡ và của widget). */
        val pages: List<List<PlacedApp>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            layout.pages.map { page -> page.mapNotNull { item -> apps[item.key]?.let { PlacedApp(item, it) } } }
        }

        /** Các trang Home gồm cả widget, dùng để vẽ lưới (duyệt một lượt O(P·N)). */
        val homePages: List<HomePage> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            layout.pages.map { page ->
                val pageApps = ArrayList<PlacedApp>(page.size)
                val pageWidgets = mutableListOf<PlacedWidget>()
                for (item in page) {
                    val app = apps[item.key]
                    if (app != null) {
                        pageApps.add(PlacedApp(item, app))
                    } else {
                        HomeWidget.parse(item.key)?.let { pageWidgets.add(PlacedWidget(item, it)) }
                    }
                }
                HomePage(apps = pageApps, widgets = pageWidgets)
            }
        }

        /** App trên Dock theo thứ tự. */
        val dock: List<LauncherApp>
            get() = layout.dock.mapNotNull { apps[it] }

        /** Các mục đã chọn mà vẫn còn trên trang Home (app có thể vừa bị gỡ cài đặt ở nơi khác). */
        val selectedOnHome: Set<String>
            get() = selectedKeys.filterTo(mutableSetOf()) { layout.pageIndexOf(it) >= 0 }

        /** Trên màn Home có widget loại [kind] không; không có thì khỏi tải dữ liệu cho nó. */
        fun hasWidget(kind: WidgetKind): Boolean =
            layout.pages.any { page -> page.any { HomeWidget.parse(it.key)?.kind == kind } }
    }
}

/** Việc chỉ làm một lần (không nằm trong state, để không lặp lại khi xoay màn hình). */
internal sealed interface LauncherEvent {
    /** Hiện thông báo ngắn. */
    data class ShowMessage(@StringRes val messageRes: Int) : LauncherEvent

    /** Vừa đổi hình nền launcher: làm lại ảnh nền mờ cho kính. */
    data object WallpaperChanged : LauncherEvent
}
