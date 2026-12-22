package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherWidgetEventBinding
import com.phamthang.launcher.databinding.WidgetLauncherCalendarBinding
import com.phamthang.launcher.model.CalendarEvent
import com.phamthang.launcher.model.WidgetSize
import java.util.Calendar

/**
 * Lịch: thứ (đỏ) và ngày lớn, kèm sự kiện sắp tới (Nhỏ: 1, Vừa: tới 3 sự kiện bên phải,
 * Lớn: lịch tháng + tới 5 sự kiện). Chưa có quyền đọc lịch thì mời chạm để cho phép.
 */
class CalendarWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherCalendarBinding.inflate(LayoutInflater.from(context), this, true)

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val now = snapshot.nowMillis
        val medium = size == WidgetSize.MEDIUM
        val large = size == WidgetSize.LARGE
        binding.tvCalendarWeekday.text = WidgetFormat.weekday(now)
        binding.tvCalendarDay.text = WidgetFormat.dayOfMonth(now)
        binding.tvCalendarMonth.visibility = if (large) View.VISIBLE else View.GONE
        binding.calendarMonthGrid.visibility = if (large) View.VISIBLE else View.GONE
        if (large) {
            binding.tvCalendarMonth.text = WidgetFormat.monthYear(now)
            bindMonthGrid(now)
        }
        if (sizeChanged || binding.calendarRoot.orientation != orientationFor(medium)) {
            applyArrangement(medium, large)
        }

        val calendar = snapshot.calendar
        val limit = when (size) {
            WidgetSize.SMALL -> SMALL_EVENTS
            WidgetSize.MEDIUM -> MEDIUM_EVENTS
            WidgetSize.LARGE -> LARGE_EVENTS
        }
        val events = calendar.events.take(limit)
        binding.calendarEvents.removeAllViews()
        when {
            !calendar.hasPermission -> addMessage(R.string.launcher_calendar_permission)
            events.isEmpty() -> addMessage(R.string.launcher_calendar_no_events)
            else -> events.forEach { addEvent(it, now) }
        }
        contentDescription = "${binding.tvCalendarWeekday.text} ${binding.tvCalendarDay.text}"
    }

    private fun orientationFor(medium: Boolean) = if (medium) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL

    /** Nhỏ: ngày trên, sự kiện dưới. Vừa: ngày trái, sự kiện phải. Lớn: ngày + lịch tháng trên, sự kiện dưới. */
    private fun applyArrangement(medium: Boolean, large: Boolean) {
        binding.calendarRoot.orientation = orientationFor(medium)
        val dateParams = binding.calendarDate.layoutParams as LinearLayout.LayoutParams
        val eventsParams = binding.calendarEvents.layoutParams as LinearLayout.LayoutParams
        if (medium) {
            dateParams.width = LinearLayout.LayoutParams.WRAP_CONTENT
            dateParams.marginEnd = resources.getDimensionPixelSize(R.dimen.launcher_widget_padding)
            eventsParams.width = 0
            eventsParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            eventsParams.topMargin = 0
            binding.calendarEvents.gravity = Gravity.CENTER_VERTICAL
        } else {
            dateParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            dateParams.marginEnd = 0
            eventsParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            eventsParams.height = 0
            eventsParams.topMargin = if (large) {
                resources.getDimensionPixelSize(R.dimen.launcher_widget_padding_small)
            } else {
                0
            }
            binding.calendarEvents.gravity = if (large) Gravity.TOP else Gravity.BOTTOM
        }
        eventsParams.weight = 1f
        binding.calendarDate.layoutParams = dateParams
        binding.calendarEvents.layoutParams = eventsParams
    }

    /** Vẽ lưới lịch tháng gọn 7 cột cho cỡ Lớn, làm nổi bật ngày hôm nay. */
    private fun bindMonthGrid(nowMillis: Long) {
        binding.calendarMonthGrid.removeAllViews()
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val startOffset = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)

        val primaryColor = ContextCompat.getColor(context, R.color.launcher_text)
        val mutedColor = ContextCompat.getColor(context, R.color.launcher_text_secondary)
        val accentColor = ContextCompat.getColor(context, R.color.launcher_widget_accent_red)
        val weekdays = resources.getStringArray(R.array.launcher_weekdays_short)

        val headerRow = createWeekRow()
        weekdays.forEach { label ->
            headerRow.addView(createDayCell(label.take(1), mutedColor, bold = true))
        }
        binding.calendarMonthGrid.addView(headerRow)

        var day = 1
        val totalCells = ((startOffset + maxDay + 6) / 7) * 7
        for (weekStart in 0 until totalCells step 7) {
            val row = createWeekRow()
            for (col in 0 until 7) {
                val cellIndex = weekStart + col
                if (cellIndex < startOffset || day > maxDay) {
                    row.addView(createDayCell("", mutedColor, bold = false))
                } else {
                    val isToday = day == today
                    row.addView(
                        createDayCell(
                            text = day.toString(),
                            color = if (isToday) accentColor else primaryColor,
                            bold = isToday,
                        )
                    )
                    day++
                }
            }
            binding.calendarMonthGrid.addView(row)
        }
    }

    private fun createWeekRow(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
    }

    private fun createDayCell(text: String, color: Int, bold: Boolean): TextView = TextView(context).apply {
        this.text = text
        setTextColor(color)
        textSize = 10f
        gravity = Gravity.CENTER
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        val padV = resources.getDimensionPixelSize(R.dimen.launcher_new_dot_padding)
        setPadding(0, padV, 0, padV)
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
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
        const val LARGE_EVENTS = 5
        const val OPAQUE = 0xFF000000.toInt()
    }
}
