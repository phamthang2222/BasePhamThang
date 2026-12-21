package com.phamthang.launcher.ui.homewidget

import com.phamthang.launcher.model.CalendarState
import com.phamthang.launcher.model.WeatherState

/** Pin của máy; [level] từ 0 tới 100, -1 nếu chưa đọc được. */
data class BatteryInfo(val level: Int = -1, val charging: Boolean = false)

/** Toàn bộ dữ liệu widget cần để vẽ, chụp tại một thời điểm. */
data class WidgetSnapshot(
    val nowMillis: Long = System.currentTimeMillis(),
    val battery: BatteryInfo = BatteryInfo(),
    val weather: WeatherState = WeatherState(),
    val calendar: CalendarState = CalendarState(),
)
