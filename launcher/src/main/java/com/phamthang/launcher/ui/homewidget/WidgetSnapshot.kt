package com.phamthang.launcher.ui.homewidget

import android.view.View
import com.phamthang.launcher.model.CalendarState
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.model.WeatherState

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
)
