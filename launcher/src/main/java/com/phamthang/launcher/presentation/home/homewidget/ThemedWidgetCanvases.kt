package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.view.View
import android.widget.ImageView
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.home.WidgetSize
import java.util.Calendar
import java.util.Locale

/*
 * Nội dung của 5 loại widget theo theme. Các con số là toạ độ và cỡ chữ lấy từ frame Figma
 * (section "Widget"), xem ThemedWidgetCanvas.
 */

/** Pin: vòng phần trăm trên mặt tròn; cỡ Vừa có chữ bên phải, cỡ Lớn có tên và trạng thái sạc ở trên. */
internal class ThemedBatteryCanvas(context: Context) : ThemedWidgetCanvas(context) {

    private val bolt = ContextCompat.getDrawable(context, R.drawable.ic_widget_battery_bolt)?.mutate()
    private val lowColor = ContextCompat.getColor(context, R.color.launcher_widget_ring_low)

    private val percent: String
        get() = snapshot.battery.level.takeIf { it >= 0 }
            ?.let { context.getString(R.string.launcher_battery_percent, it) }
            ?: UNKNOWN_LEVEL

    override fun onRender() {
        contentDescription = context.getString(R.string.launcher_widget_battery) + " " + percent
    }

    override fun drawContent(canvas: Canvas) {
        val charging = snapshot.battery.charging
        when (size) {
            WidgetSize.SMALL -> {
                drawDial(canvas, cx = 78f, cy = 78f, radius = 59f, ring = 51f, stroke = 8f)
                if (charging) drawBolt(canvas, cx = 78f, cy = 57f, height = 24f)
                canvas.text(percent, 78f, if (charging) 88f else 78f, 30f, colors.primary, 80f, isBold = true)
            }

            WidgetSize.MEDIUM -> {
                drawDial(canvas, cx = 55f, cy = 66.6f, radius = 41f, ring = 34.5f, stroke = 5f)
                drawBolt(canvas, cx = 55f, cy = 66.6f, height = 32f)
                val label = context.getString(R.string.launcher_widget_battery)
                canvas.text(label, 146f, 47.5f, 14f, colors.secondary, 84f)
                canvas.text(percent, 146f, 77f, 31f, colors.primary, 84f, isBold = true)
            }

            WidgetSize.LARGE -> {
                val statusRes = when {
                    snapshot.battery.isFull -> R.string.launcher_battery_full
                    charging -> R.string.launcher_battery_charging
                    else -> R.string.launcher_battery_not_charging
                }
                val label = context.getString(R.string.launcher_widget_battery)
                canvas.pill(label, 16f, 19f, 102f, 49f, 15.5f, colors.primary)
                canvas.pill(context.getString(statusRes), 215f, 19f, 313f, 49f, 15.5f, colors.secondary)
                drawDial(canvas, cx = 164f, cy = 100f, radius = 68.5f, ring = 57.5f, stroke = 8.5f)
                if (charging) drawBolt(canvas, cx = 164f, cy = 79f, height = 30f)
                canvas.text(percent, 164f, if (charging) 115f else 100f, 34f, colors.primary, 92f, isBold = true)
            }
        }
    }

    private fun drawDial(canvas: Canvas, cx: Float, cy: Float, radius: Float, ring: Float, stroke: Float) {
        val battery = snapshot.battery
        val isLow = battery.level in 0..LOW_LEVEL && !battery.charging
        canvas.disc(cx, cy, radius, colors.surface)
        canvas.arc(cx, cy, ring, stroke, FULL_CIRCLE, faded(colors.secondary, TRACK_ALPHA))
        val sweep = FULL_CIRCLE * battery.level.coerceIn(0, MAX_LEVEL) / MAX_LEVEL
        if (sweep > 0f) canvas.arc(cx, cy, ring, stroke, sweep, if (isLow) lowColor else colors.secondary)
    }

    private fun drawBolt(canvas: Canvas, cx: Float, cy: Float, height: Float) {
        val icon = bolt ?: return
        // Vẽ ở khung lớn gấp nhiều lần rồi thu lại, vì khung của drawable chỉ nhận số nguyên.
        val half = (height * BOLT_PRECISION / 2f).toInt()
        icon.setTint(colors.accent)
        icon.setBounds(-half, -half, half, half)
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(1f / BOLT_PRECISION, 1f / BOLT_PRECISION)
        icon.draw(canvas)
        canvas.restore()
    }

    private companion object {
        const val UNKNOWN_LEVEL = "--"
        const val LOW_LEVEL = 20
        const val MAX_LEVEL = 100
        const val FULL_CIRCLE = 360f
        const val TRACK_ALPHA = 0.15f
        const val BOLT_PRECISION = 8f
    }
}

/** Lịch tháng trên bảng màu surface; cỡ Vừa có thêm thứ, ngày và tháng ở bên trái. */
internal class ThemedCalendarCanvas(context: Context) : ThemedWidgetCanvas(context) {

    /** Vị trí và cỡ chữ của lưới ngày. Tháng có 6 tuần thì các hàng tự sát lại để không vượt quá [bottom]. */
    private data class Grid(
        val firstColumn: Float,
        val columnStep: Float,
        val weekdayY: Float,
        val weekdaySize: Float,
        val firstRow: Float,
        val rowStep: Float,
        val bottom: Float,
        val daySize: Float,
        val todayRadius: Float,
    )

    override fun onRender() {
        contentDescription = WidgetFormat.longDate(snapshot.nowMillis)
    }

    override fun drawContent(canvas: Canvas) {
        val now = snapshot.nowMillis
        when (size) {
            WidgetSize.SMALL -> {
                canvas.box(6f, 6f, 150f, 150f, 20f, colors.surface)
                canvas.text(WidgetFormat.monthUpper(now), 78f, 19.5f, 12f, colors.primary, 120f, isBold = true)
                drawGrid(canvas, Grid(22f, 18.7f, 41.5f, 8.5f, 59.5f, 18f, 143f, 10f, 9f))
            }

            WidgetSize.MEDIUM -> {
                canvas.text(WidgetFormat.weekday(now), 63f, 27f, 12.5f, colors.primary, 106f)
                canvas.text(WidgetFormat.dayOfMonth(now), 63f, 64f, 47f, colors.primary, 106f, isBold = true)
                canvas.pill(WidgetFormat.monthYear(now), 7f, 94f, 119f, 113f, 14.5f, colors.primary)
                canvas.box(126f, 7f, 320f, 126f, 18f, colors.surface)
                canvas.text(WidgetFormat.monthUpper(now), 223f, 17.5f, 11f, colors.primary, 160f, isBold = true)
                drawGrid(canvas, Grid(148f, 25f, 35f, 8.5f, 51f, 14.8f, 118f, 9.5f, 7.5f))
            }

            WidgetSize.LARGE -> {
                canvas.box(13f, 12f, 315f, 177f, 26f, colors.surface)
                canvas.text(WidgetFormat.monthYear(now), 164f, 29.5f, 20f, colors.primary, 260f, isBold = true)
                drawGrid(canvas, Grid(47f, 39f, 56f, 14f, 76f, 20f, 167f, 15f, 10f))
            }
        }
    }

    private fun drawGrid(canvas: Canvas, grid: Grid) {
        val weekend = faded(colors.primary, WEEKEND_ALPHA)
        val columnWidth = grid.columnStep
        resources.getStringArray(com.phamthang.launcher.coredata.R.array.launcher_weekdays_short).forEachIndexed { index, name ->
            val label = name.take(1).uppercase(Locale.getDefault())
            val x = grid.firstColumn + index * grid.columnStep
            canvas.text(label, x, grid.weekdayY, grid.weekdaySize, colors.secondary, columnWidth)
        }
        val calendar = Calendar.getInstance().apply { timeInMillis = snapshot.nowMillis }
        val today = calendar.get(Calendar.DAY_OF_MONTH)
        val days = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        val offset = calendar.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val lastRow = (offset + days - 1) / DAYS_PER_WEEK
        val rowStep = grid.rowStep.coerceAtMost((grid.bottom - grid.firstRow) / lastRow)
        for (day in 1..days) {
            val cell = offset + day - 1
            val column = cell % DAYS_PER_WEEK
            val x = grid.firstColumn + column * grid.columnStep
            val y = grid.firstRow + cell / DAYS_PER_WEEK * rowStep
            if (day == today) canvas.disc(x, y, grid.todayRadius, colors.accent)
            val color = when {
                day == today -> colors.onAccent
                column == 0 || column == DAYS_PER_WEEK - 1 -> weekend
                else -> colors.primary
            }
            canvas.text(day.toString(), x, y, grid.daySize, color, columnWidth, isBold = day == today)
        }
    }

    private companion object {
        const val DAYS_PER_WEEK = 7
        const val WEEKEND_ALPHA = 0.65f
    }
}

/** Đồng hồ kim dùng lại [AnalogClockFaceView] với màu của theme, nên kim giây vẫn chạy. */
internal class ThemedAnalogClockCanvas(context: Context) : ThemedWidgetCanvas(context) {

    private val face = AnalogClockFaceView(context).also(::addView)

    override fun onRender() {
        face.applyColors(
            face = colors.surface,
            border = faded(colors.accent, BORDER_ALPHA),
            hand = colors.primary,
            tick = colors.secondary,
            second = colors.accent,
        )
        face.timeMillis = System.currentTimeMillis()
        contentDescription = WidgetFormat.time(context, snapshot.nowMillis)
    }

    override fun childBounds(child: View): RectF = when (size) {
        WidgetSize.SMALL -> RectF(14.5f, 14.5f, 141.5f, 141.5f)
        WidgetSize.MEDIUM -> RectF(12.5f, 20.1f, 105.5f, 113.1f)
        WidgetSize.LARGE -> RectF(97f, 11f, 231f, 145f)
    }

    override fun drawContent(canvas: Canvas) {
        val now = snapshot.nowMillis
        when (size) {
            WidgetSize.SMALL -> Unit
            WidgetSize.MEDIUM -> {
                canvas.text(WidgetFormat.time(context, now), 150f, 55f, 28f, colors.primary, 78f, isBold = true)
                canvas.text(WidgetFormat.shortDate(now), 150f, 83.5f, 12.5f, colors.secondary, 78f)
            }

            WidgetSize.LARGE ->
                canvas.pill(WidgetFormat.shortDate(now), 107f, 151f, 221f, 178f, 14.5f, colors.primary)
        }
    }

    private companion object {
        const val BORDER_ALPHA = 0.45f
    }
}

/** Ngày và giờ dạng số; cỡ Lớn là hai ô lật giờ và phút. */
internal class ThemedDayCanvas(context: Context) : ThemedWidgetCanvas(context) {

    override fun onRender() {
        contentDescription = WidgetFormat.time(context, snapshot.nowMillis) + ", " +
            WidgetFormat.longDate(snapshot.nowMillis)
    }

    override fun drawContent(canvas: Canvas) {
        val now = snapshot.nowMillis
        val time = WidgetFormat.time(context, now)
        when (size) {
            WidgetSize.SMALL -> {
                canvas.text(WidgetFormat.shortUpperDate(now), 78f, 21.5f, 12.5f, colors.primary, 132f, isBold = true)
                canvas.text(time, 78f, 54f, 37f, colors.primary, 132f, isBold = true)
            }

            WidgetSize.MEDIUM -> {
                canvas.text(WidgetFormat.weekday(now), 85f, 25.5f, 14f, colors.secondary, 140f, isBold = true)
                canvas.text(time, 85f, 65f, 46f, colors.primary, 140f, isBold = true)
                canvas.text(WidgetFormat.monthDay(now), 85f, 105f, 17f, faded(colors.primary, DATE_ALPHA), 140f)
            }

            WidgetSize.LARGE -> {
                canvas.pill(WidgetFormat.shortUpperDate(now), 93f, 12f, 235f, 41f, 16.5f, colors.secondary, isBold = true)
                drawFlipTile(canvas, left = 17f, value = time.substringBefore(':'))
                drawFlipTile(canvas, left = 170f, value = time.substringAfter(':'))
            }
        }
    }

    private fun drawFlipTile(canvas: Canvas, left: Float, value: String) {
        val right = left + TILE_WIDTH
        canvas.box(left, 53f, right, 165f, 26f, colors.surface)
        canvas.text(value.padStart(2, '0'), left + TILE_WIDTH / 2f, 109f, 74f, colors.primary, 116f, isBold = true)
        canvas.box(left, 108.5f, right, 109.5f, 0f, faded(colors.primary, FOLD_ALPHA))
        canvas.box(left + 1f, 101f, left + 6f, 117f, 2f, colors.accent)
        canvas.box(right - 6f, 101f, right - 1f, 117f, 2f, colors.accent)
    }

    private companion object {
        const val TILE_WIDTH = 141f
        const val DATE_ALPHA = 0.8f
        const val FOLD_ALPHA = 0.18f
    }
}

/** Gợi ý 4 ứng dụng: cỡ Nhỏ xếp 2x2, cỡ Vừa một hàng; icon theo bộ icon đang dùng trên Home. */
internal class ThemedAppsCanvas(context: Context) : ThemedWidgetCanvas(context) {

    private val icons = List(MAX_APPS) {
        ImageView(context).also { icon ->
            icon.scaleType = ImageView.ScaleType.FIT_CENTER
            addView(icon)
        }
    }
    private val apps: List<LauncherApp> get() = snapshot.suggestedApps.take(MAX_APPS)

    override fun onRender() {
        contentDescription = context.getString(R.string.launcher_widget_app_suggestions)
        val launch = snapshot.onLaunchApp
        icons.forEachIndexed { index, icon ->
            val app = apps.getOrNull(index)
            icon.visibility = if (app == null) INVISIBLE else VISIBLE
            icon.setOnClickListener(null)
            icon.isClickable = false
            if (app == null) return@forEachIndexed
            icon.contentDescription = app.label
            snapshot.bindIcon?.invoke(icon, app)
            if (launch != null) icon.setOnClickListener { launch(app, icon) }
        }
    }

    override fun childBounds(child: View): RectF {
        val index = icons.indexOf(child)
        val isMedium = size != WidgetSize.SMALL
        val side = if (isMedium) 58f else 46f
        val left = if (isMedium) 19.5f + index * 77f else if (index % 2 == 0) 20f else 90f
        val top = if (isMedium) 26f else if (index < 2) 11f else 82f
        return RectF(left, top, left + side, top + side)
    }

    override fun drawContent(canvas: Canvas) {
        val isMedium = size != WidgetSize.SMALL
        apps.forEachIndexed { index, app ->
            val icon = childBounds(icons[index])
            val gap = if (isMedium) 13f else 10f
            val textSize = if (isMedium) 13.5f else 10f
            canvas.label(app.label, icon.centerX(), icon.bottom + gap, textSize, if (isMedium) 72f else 64f)
        }
    }

    /** Tên app dài thì cắt bớt và thêm dấu "…", vì thu nhỏ quá sẽ không đọc được. */
    private fun Canvas.label(name: String, cx: Float, cy: Float, textSize: Float, maxWidth: Float) {
        val maxChars = (maxWidth / (textSize * AVERAGE_CHAR_WIDTH)).toInt()
        val value = if (name.length > maxChars) name.take(maxChars - 1).trimEnd() + "…" else name
        text(value, cx, cy, textSize, colors.primary, maxWidth)
    }

    private companion object {
        const val MAX_APPS = 4
        const val AVERAGE_CHAR_WIDTH = 0.56f
    }
}
