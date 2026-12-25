package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.WidgetColors

/** Tạo nội dung widget theo loại, và thẻ xem trước cho bảng Thêm widget. */
object HomeWidgetViews {

    /** Tỉ lệ cao/rộng của thẻ widget Vừa (giống iOS: khoảng 2,1 : 1). */
    const val MEDIUM_ASPECT = 0.47f

    /** Tỉ lệ cao/rộng của thẻ Vừa khi có theme, đúng bằng tỉ lệ ảnh nền (328x133) để không bị cắt. */
    const val THEMED_MEDIUM_ASPECT = 0.406f

    /**
     * Tỉ lệ cao/rộng của thẻ Lớn khi có theme, đúng bằng tỉ lệ ảnh nền (328x339). Ảnh đã bo góc sẵn,
     * nên thẻ vuông sẽ cắt phẳng 4 góc ở cạnh trên và dưới.
     */
    const val THEMED_LARGE_ASPECT = 339f / 328f

    /** Tỉ lệ cao/rộng của thẻ theo cỡ widget; giao diện gốc thì Nhỏ (2×2) và Lớn (4×4) là hình vuông. */
    fun aspectOf(size: WidgetSize, isThemed: Boolean = false): Float = when {
        size == WidgetSize.MEDIUM -> if (isThemed) THEMED_MEDIUM_ASPECT else MEDIUM_ASPECT
        size == WidgetSize.LARGE && isThemed -> THEMED_LARGE_ASPECT
        else -> 1f
    }

    /** Tạo view nội dung ứng với loại widget. */
    fun createContent(context: Context, kind: WidgetKind): BaseWidgetContent = when (kind) {
        WidgetKind.CLOCK -> ClockWidgetView(context)
        WidgetKind.ANALOG_CLOCK -> AnalogClockWidgetView(context)
        WidgetKind.WEATHER -> WeatherWidgetView(context)
        WidgetKind.CALENDAR -> CalendarWidgetView(context)
        WidgetKind.BATTERY -> BatteryWidgetView(context)
        WidgetKind.PHOTO -> PhotoWidgetView(context)
        WidgetKind.APP_SUGGESTIONS -> AppSuggestionsWidgetView(context)
    }

    /** Thẻ widget có nội dung thật (dùng dữ liệu hiện tại) để xem trước trong bảng Thêm widget. */
    fun createPreviewCard(context: Context, kind: WidgetKind, size: WidgetSize, snapshot: WidgetSnapshot): View {
        val card = FrameLayout(context).apply {
            background = ContextCompat.getDrawable(context, R.drawable.bg_launcher_widget_card)
            clipToOutline = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        val content = createContent(context, kind)
        card.addView(
            content,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        content.render(snapshot, size)
        return card
    }

    /**
     * Thẻ xem trước widget theo theme với màu [colors]. Nơi gọi tự đưa ảnh nền vào
     * [ThemedWidgetView.backgroundView], vì lúc xem trước ảnh chưa được tải về máy.
     */
    fun createThemedPreviewCard(
        context: Context,
        kind: WidgetKind,
        size: WidgetSize,
        snapshot: WidgetSnapshot,
        colors: WidgetColors,
    ): ThemedWidgetView = ThemedWidgetView(context, kind).apply {
        background = ContextCompat.getDrawable(context, R.drawable.bg_launcher_widget_card)
        clipToOutline = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        renderContent(snapshot, size, colors)
    }

    /** Tên loại widget trong bảng Thêm widget. */
    @StringRes
    fun nameRes(kind: WidgetKind): Int = when (kind) {
        WidgetKind.WEATHER -> R.string.launcher_widget_weather
        WidgetKind.CALENDAR -> R.string.launcher_widget_calendar
        WidgetKind.ANALOG_CLOCK -> R.string.launcher_widget_clock
        WidgetKind.BATTERY -> R.string.launcher_widget_battery
        WidgetKind.PHOTO -> R.string.launcher_widget_photo
        WidgetKind.CLOCK -> R.string.launcher_widget_day
        WidgetKind.APP_SUGGESTIONS -> R.string.launcher_widget_app_suggestions
    }

    /** Mô tả loại widget trong màn chi tiết Thêm widget. */
    @StringRes
    fun descriptionRes(kind: WidgetKind): Int = when (kind) {
        WidgetKind.WEATHER -> R.string.launcher_widget_weather_desc
        WidgetKind.CALENDAR -> R.string.launcher_widget_calendar_desc
        WidgetKind.ANALOG_CLOCK -> R.string.launcher_widget_clock_desc
        WidgetKind.BATTERY -> R.string.launcher_widget_battery_desc
        WidgetKind.PHOTO -> R.string.launcher_widget_photo_desc
        WidgetKind.CLOCK -> R.string.launcher_widget_day_desc
        WidgetKind.APP_SUGGESTIONS -> R.string.launcher_widget_app_suggestions_desc
    }
}
