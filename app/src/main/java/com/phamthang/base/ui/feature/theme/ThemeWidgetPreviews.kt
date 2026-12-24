package com.phamthang.base.ui.feature.theme

import com.phamthang.base.R
import com.phamthang.launcher.domain.model.calendar.CalendarState
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherReport
import com.phamthang.launcher.domain.model.weather.WeatherState
import com.phamthang.launcher.domain.model.weather.WeatherStatus
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.domain.model.theme.ThemeItem
import com.phamthang.launcher.domain.model.theme.WidgetBackgroundKey
import com.phamthang.launcher.presentation.home.homewidget.BatteryInfo
import com.phamthang.launcher.presentation.home.homewidget.HomeWidgetViews
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot

/** Các loại widget mà bộ widget của theme có. Bộ widget gốc (không có màu riêng) có mọi loại trừ widget Ảnh. */
val ThemeItem.widgetKinds: Set<WidgetKind>
    get() {
        val set = widgetSet ?: return emptySet()
        return if (set.colors == null) {
            WidgetKind.entries.toSet() - WidgetKind.PHOTO
        } else {
            set.backgrounds.keys.map { it.kind }.toSet()
        }
    }

/**
 * Thay nội dung khung bằng widget [kind] cỡ [size] của [theme], vẽ với dữ liệu mẫu.
 * Theme từ server lấy ảnh nền thẳng từ link vì lúc xem trước chưa tải về máy.
 */
fun ScaledPreviewLayout.showThemeWidget(theme: ThemeItem, kind: WidgetKind, size: WidgetSize) {
    removeAllViews()
    contentWidthDp = if (size == WidgetSize.SMALL) {
        ScaledPreviewLayout.SMALL_WIDTH_DP
    } else {
        ScaledPreviewLayout.MEDIUM_WIDTH_DP
    }
    val set = theme.widgetSet ?: return
    val snapshot = sampleSnapshot(theme)
    val colors = set.colors
    if (colors == null) {
        addView(HomeWidgetViews.createPreviewCard(context, kind, size, snapshot))
        return
    }
    val card = HomeWidgetViews.createThemedPreviewCard(context, kind, size, snapshot, colors)
    card.backgroundView.loadThemeImage(set.backgrounds[WidgetBackgroundKey(kind, size)], theme.version)
    addView(card)
}

/** Dữ liệu mẫu giống Figma, để ảnh xem trước luôn đủ nội dung dù máy chưa cấp quyền lịch hay vị trí. */
private fun ScaledPreviewLayout.sampleSnapshot(theme: ThemeItem): WidgetSnapshot {
    val icons = theme.iconPack?.icons.orEmpty()
    return WidgetSnapshot(
        battery = BatteryInfo(level = SAMPLE_BATTERY, charging = true),
        weather = WeatherState(
            status = WeatherStatus.READY,
            report = WeatherReport(
                placeName = context.getString(R.string.theme_sample_city),
                temperature = SAMPLE_TEMPERATURE,
                condition = WeatherCondition.PARTLY_CLOUDY,
                isDay = true,
                high = SAMPLE_HIGH,
                low = SAMPLE_LOW,
                hourly = emptyList(),
                fetchedAtMillis = System.currentTimeMillis(),
            ),
        ),
        calendar = CalendarState(hasPermission = true),
        suggestedApps = SAMPLE_APPS.map { it.toSampleApp() },
        bindIcon = { view, app -> view.loadThemeImage(icons[IconSlot.fromSlotId(app.key)], theme.version) },
        hasIconPack = true,
    )
}

/** App giả cho ảnh xem trước: key là id của icon để tra ra ảnh trong bộ icon của theme. */
private fun IconSlot.toSampleApp() = LauncherApp(
    key = slotId,
    packageName = slotId,
    activityName = slotId,
    label = displayName,
    category = -1,
)

private const val SAMPLE_BATTERY = 82
private const val SAMPLE_TEMPERATURE = 27
private const val SAMPLE_HIGH = 32
private const val SAMPLE_LOW = 24
private val SAMPLE_APPS = listOf(IconSlot.MAIL, IconSlot.PHOTOS, IconSlot.MAPS, IconSlot.NOTES)
