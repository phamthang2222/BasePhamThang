package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherWidgetEventBinding
import com.phamthang.launcher.databinding.WidgetLauncherCalendarBinding
import com.phamthang.launcher.domain.model.calendar.CalendarEvent
import com.phamthang.launcher.domain.model.home.WidgetSize
import java.util.Calendar
import java.util.Locale

/**
 * Lịch: nền trắng, tháng viết hoa màu xanh dương, lưới 7 cột theo tuần (S M T W T F S),
 * ngày hôm nay nổi bật trong vòng tròn xanh. Cỡ Vừa/Lớn hiện thêm danh sách sự kiện.
 */
internal class CalendarWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherCalendarBinding.inflate(LayoutInflater.from(context), this, true)

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val now = snapshot.nowMillis
        val medium = size == WidgetSize.MEDIUM
        val large = size == WidgetSize.LARGE

        binding.tvCalendarMonth.text = WidgetFormat.monthUpper(now)
        bindMonthGrid(now)

        if (sizeChanged || binding.calendarRoot.orientation != orientationFor(medium)) {
            applyArrangement(medium, large)
        }

        val showEvents = medium || large
        binding.calendarEvents.visibility = if (showEvents) View.VISIBLE else View.GONE
        if (showEvents) {
            val calendar = snapshot.calendar
            val limit = if (large) LARGE_EVENTS else MEDIUM_EVENTS
            val events = calendar.events.take(limit)
            binding.calendarEvents.removeAllViews()
            when {
                !calendar.hasPermission -> addMessage(R.string.launcher_calendar_permission)
                events.isEmpty() -> addMessage(R.string.launcher_calendar_no_events)
                else -> events.forEach { addEvent(it, now) }
            }
        }
        contentDescription = "${binding.tvCalendarMonth.text} ${WidgetFormat.dayOfMonth(now)}"
    }

    private fun orientationFor(medium: Boolean) = if (medium) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL

    private fun applyArrangement(medium: Boolean, large: Boolean) {
        binding.calendarRoot.orientation = orientationFor(medium)
        val panelParams = binding.calendarMonthPanel.layoutParams as LinearLayout.LayoutParams
        val eventsParams = binding.calendarEvents.layoutParams as LinearLayout.LayoutParams
        if (medium) {
            panelParams.width = 0
            panelParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            panelParams.weight = 1.15f
            panelParams.marginEnd = resources.getDimensionPixelSize(R.dimen.launcher_widget_padding_small)
            eventsParams.width = 0
            eventsParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            eventsParams.weight = 1f
            eventsParams.topMargin = 0
            binding.calendarEvents.gravity = Gravity.CENTER_VERTICAL
        } else {
            panelParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            panelParams.height = LinearLayout.LayoutParams.WRAP_CONTENT
            panelParams.weight = 0f
            panelParams.marginEnd = 0
            eventsParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            eventsParams.height = 0
            eventsParams.weight = 1f
            eventsParams.topMargin = if (large) {
                resources.getDimensionPixelSize(R.dimen.launcher_widget_padding_small)
            } else {
                0
            }
            binding.calendarEvents.gravity = Gravity.TOP
        }
        binding.calendarMonthPanel.layoutParams = panelParams
        binding.calendarEvents.layoutParams = eventsParams
    }

    /** Vẽ lưới lịch tháng 7 cột: S M T W T F S, cuối tuần màu xám, hôm nay vòng tròn xanh. */
    private fun bindMonthGrid(nowMillis: Long) {
        binding.calendarMonthGrid.removeAllViews()
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val startOffset = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)

        val dayColor = ContextCompat.getColor(context, R.color.launcher_widget_calendar_day)
        val mutedColor = ContextCompat.getColor(context, R.color.launcher_widget_calendar_muted)
        val weekdays = resources.getStringArray(com.phamthang.launcher.coredata.R.array.launcher_weekdays_short)

        val headerRow = createWeekRow()
        weekdays.forEach { label ->
            headerRow.addView(createDayCell(label.take(1).uppercase(Locale.getDefault()), mutedColor, bold = true, isToday = false))
        }
        binding.calendarMonthGrid.addView(headerRow)

        var day = 1
        val totalCells = ((startOffset + maxDay + 6) / 7) * 7
        for (weekStart in 0 until totalCells step 7) {
            val row = createWeekRow()
            for (col in 0 until 7) {
                val cellIndex = weekStart + col
                if (cellIndex < startOffset || day > maxDay) {
                    row.addView(createDayCell("", mutedColor, bold = false, isToday = false))
                } else {
                    val isToday = day == today
                    val isWeekend = col == 0 || col == 6
                    val textColor = when {
                        isToday -> Color.WHITE
                        isWeekend -> mutedColor
                        else -> dayColor
                    }
                    row.addView(
                        createDayCell(
                            text = day.toString(),
                            color = textColor,
                            bold = isToday,
                            isToday = isToday,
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
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
    }

    private fun createDayCell(text: String, color: Int, bold: Boolean, isToday: Boolean): View {
        val dotSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            TODAY_DOT_DP,
            resources.displayMetrics,
        ).toInt()
        val label = TextView(context).apply {
            this.text = text
            setTextColor(color)
            textSize = 9.5f
            gravity = Gravity.CENTER
            includeFontPadding = false
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            if (isToday) {
                setBackgroundResource(R.drawable.bg_widget_calendar_today)
            }
            layoutParams = FrameLayout.LayoutParams(dotSize, dotSize, Gravity.CENTER)
        }
        return FrameLayout(context).apply {
            addView(label)
            layoutParams = LinearLayout.LayoutParams(0, dotSize, 1f)
        }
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
        const val MEDIUM_EVENTS = 3
        const val LARGE_EVENTS = 5
        const val TODAY_DOT_DP = 17f
        const val OPAQUE = 0xFF000000.toInt()
    }
}
