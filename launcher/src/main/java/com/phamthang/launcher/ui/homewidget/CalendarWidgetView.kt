package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherWidgetEventBinding
import com.phamthang.launcher.databinding.WidgetLauncherCalendarBinding
import com.phamthang.launcher.model.CalendarEvent
import com.phamthang.launcher.model.WidgetSize

/**
 * Lịch: thứ (đỏ) và ngày lớn, kèm sự kiện sắp tới (Nhỏ: 1, Vừa: tới 3 sự kiện bên phải).
 * Chưa có quyền đọc lịch thì mời chạm để cho phép.
 */
class CalendarWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherCalendarBinding.inflate(LayoutInflater.from(context), this, true)

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val now = snapshot.nowMillis
        val medium = size == WidgetSize.MEDIUM
        binding.tvCalendarWeekday.text = WidgetFormat.weekday(now)
        binding.tvCalendarDay.text = WidgetFormat.dayOfMonth(now)
        if (sizeChanged || binding.calendarRoot.orientation != orientationFor(medium)) applyArrangement(medium)

        val calendar = snapshot.calendar
        val events = calendar.events.take(if (medium) MEDIUM_EVENTS else SMALL_EVENTS)
        binding.calendarEvents.removeAllViews()
        when {
            !calendar.hasPermission -> addMessage(R.string.launcher_calendar_permission)
            events.isEmpty() -> addMessage(R.string.launcher_calendar_no_events)
            else -> events.forEach { addEvent(it, now) }
        }
        contentDescription = "${binding.tvCalendarWeekday.text} ${binding.tvCalendarDay.text}"
    }

    private fun orientationFor(medium: Boolean) = if (medium) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL

    /** Nhỏ: ngày ở trên, sự kiện ở dưới. Vừa: ngày bên trái, sự kiện bên phải. */
    private fun applyArrangement(medium: Boolean) {
        binding.calendarRoot.orientation = orientationFor(medium)
        val dateParams = binding.calendarDate.layoutParams as LinearLayout.LayoutParams
        val eventsParams = binding.calendarEvents.layoutParams as LinearLayout.LayoutParams
        if (medium) {
            dateParams.width = LinearLayout.LayoutParams.WRAP_CONTENT
            dateParams.marginEnd = resources.getDimensionPixelSize(R.dimen.launcher_widget_padding)
            eventsParams.width = 0
            eventsParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            binding.calendarEvents.gravity = Gravity.CENTER_VERTICAL
        } else {
            dateParams.marginEnd = 0
            eventsParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            eventsParams.height = 0
            binding.calendarEvents.gravity = Gravity.BOTTOM
        }
        eventsParams.weight = 1f
        binding.calendarDate.layoutParams = dateParams
        binding.calendarEvents.layoutParams = eventsParams
    }

    /** Thêm một dòng sự kiện: vạch màu của lịch, tên và giờ. */
    private fun addEvent(event: CalendarEvent, now: Long) {
        val row = ItemLauncherWidgetEventBinding.inflate(LayoutInflater.from(context), binding.calendarEvents, false)
        row.tvEventTitle.text = event.title.ifBlank { context.getString(R.string.launcher_calendar_untitled) }
        row.tvEventTime.text = when {
            event.allDay -> context.getString(R.string.launcher_calendar_all_day)
            event.beginMillis <= now -> context.getString(
                R.string.launcher_calendar_until,
                WidgetFormat.time(context, event.endMillis),
            )
            else -> context.getString(
                R.string.launcher_calendar_range,
                WidgetFormat.time(context, event.beginMillis),
                WidgetFormat.time(context, event.endMillis),
            )
        }
        if (event.color != 0) row.eventColor.setBackgroundColor(event.color or OPAQUE)
        binding.calendarEvents.addView(row.root)
    }

    /** Thêm dòng thông báo thay cho sự kiện (chưa có quyền, không có sự kiện). */
    private fun addMessage(textRes: Int) {
        val row = ItemLauncherWidgetEventBinding.inflate(LayoutInflater.from(context), binding.calendarEvents, false)
        row.eventColor.visibility = View.GONE
        row.tvEventTitle.visibility = View.GONE
        row.tvEventTime.maxLines = 2
        row.tvEventTime.setText(textRes)
        binding.calendarEvents.addView(row.root)
    }

    private companion object {
        const val SMALL_EVENTS = 1
        const val MEDIUM_EVENTS = 3
        const val OPAQUE = 0xFF000000.toInt()
    }
}
