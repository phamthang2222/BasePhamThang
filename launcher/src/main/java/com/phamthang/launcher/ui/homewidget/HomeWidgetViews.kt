package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.glass.GlassView
import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.model.WidgetSize

/** Tạo nội dung widget theo loại, và thẻ xem trước cho bảng Thêm widget. */
object HomeWidgetViews {

    /** Tỉ lệ cao/rộng của thẻ widget Vừa (giống iOS: khoảng 2,1 : 1). */
    const val MEDIUM_ASPECT = 0.47f

    /** Tỉ lệ cao/rộng của thẻ theo cỡ widget: Nhỏ (2×2) và Lớn (4×4) là hình vuông. */
    fun aspectOf(size: WidgetSize): Float = if (size == WidgetSize.MEDIUM) MEDIUM_ASPECT else 1f

    /** Tạo view nội dung ứng với loại widget. */
    fun createContent(context: Context, kind: WidgetKind): BaseWidgetContent = when (kind) {
        WidgetKind.CLOCK -> ClockWidgetView(context)
        WidgetKind.ANALOG_CLOCK -> AnalogClockWidgetView(context)
        WidgetKind.WEATHER -> WeatherWidgetView(context)
        WidgetKind.CALENDAR -> CalendarWidgetView(context)
        WidgetKind.BATTERY -> BatteryWidgetView(context)
    }

    /** Thẻ widget có nội dung thật (dùng dữ liệu hiện tại) để xem trước trong bảng Thêm widget. */
    fun createPreviewCard(context: Context, kind: WidgetKind, size: WidgetSize, snapshot: WidgetSnapshot): View {
        val card = GlassView(context).apply {
            cornerRadius = context.resources.getDimension(R.dimen.launcher_widget_radius)
            tintColor = ContextCompat.getColor(context, R.color.launcher_widget_fill)
            fallbackTint = ContextCompat.getColor(context, R.color.launcher_widget_fill_fallback)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        val content = createContent(context, kind)
        card.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        content.render(snapshot, size)
        return card
    }

    /** Tên loại widget trong bảng Thêm widget. */
    @StringRes
    fun nameRes(kind: WidgetKind): Int = when (kind) {
        WidgetKind.CLOCK -> R.string.launcher_widget_clock
        WidgetKind.ANALOG_CLOCK -> R.string.launcher_widget_analog_clock
        WidgetKind.WEATHER -> R.string.launcher_widget_weather
        WidgetKind.CALENDAR -> R.string.launcher_widget_calendar
        WidgetKind.BATTERY -> R.string.launcher_widget_battery
    }
}
