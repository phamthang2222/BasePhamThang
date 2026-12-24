package com.phamthang.launcher.presentation.home.homewidget

import android.view.View
import android.widget.ImageView
import com.phamthang.launcher.domain.model.calendar.CalendarState
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.weather.WeatherState
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.presentation.home.state.HomeWidgetTheme

/** Pin của máy; [level] từ 0 tới 100, -1 nếu chưa đọc được. */
data class BatteryInfo(
    val level: Int = -1,
    val charging: Boolean = false,
    val isFull: Boolean = false,
)

/** Toàn bộ dữ liệu widget cần để vẽ, chụp tại một thời điểm. */
data class WidgetSnapshot(
    val nowMillis: Long = System.currentTimeMillis(),
    val battery: BatteryInfo = BatteryInfo(),
    val weather: WeatherState = WeatherState(),
    val calendar: CalendarState = CalendarState(),
    val suggestedApps: List<LauncherApp> = emptyList(),
    val photoUris: Map<String, String> = emptyMap(),
    val onLaunchApp: ((LauncherApp, View) -> Unit)? = null,
    /** Theme của từng widget trên Home, theo key; không có thì widget dùng giao diện gốc. */
    val widgetThemes: Map<String, HomeWidgetTheme> = emptyMap(),
    /** Gắn icon app giống trên Home (theo bộ icon đang dùng) vào một ImageView. */
    val bindIcon: ((ImageView, LauncherApp) -> Unit)? = null,
    /** Đang dùng bộ icon của theme: widget Gợi ý ứng dụng gốc cũng phải theo bộ icon đó. */
    val hasIconPack: Boolean = false,
) {
    /** Theme của widget [key] ở cỡ [size]; null nếu chưa áp dụng theme hoặc theme không có ảnh cho cỡ này. */
    fun themeOf(key: String?, size: WidgetSize): HomeWidgetTheme? =
        key?.let(widgetThemes::get)?.takeIf { size in it.backgrounds }
}
