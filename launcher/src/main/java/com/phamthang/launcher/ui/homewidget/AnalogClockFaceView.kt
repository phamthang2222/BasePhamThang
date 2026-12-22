package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Mặt đồng hồ kim tròn kiểu iOS: nền trắng, vạch giờ, kim giờ và kim phút (cập nhật mỗi phút). */
class AnalogClockFaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_widget_clock_face)
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_widget_clock_tick)
        strokeCap = Paint.Cap.ROUND
    }
    private val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_widget_clock_hand)
        strokeCap = Paint.Cap.ROUND
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_widget_accent_red)
    }
    private val calendar = Calendar.getInstance()

    /** Thời điểm đang hiện trên mặt đồng hồ. */
    var timeMillis: Long = System.currentTimeMillis()
        set(value) {
            field = value
            invalidate()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val radius = min(width, height) / 2f
        if (radius <= 0f) return
        val cx = width / 2f
        val cy = height / 2f
        canvas.drawCircle(cx, cy, radius, facePaint)

        for (i in 0 until TICKS) {
            val angle = Math.toRadians(i * DEGREES_PER_TICK)
            val major = i % 5 == 0
            tickPaint.strokeWidth = radius * if (major) 0.035f else 0.015f
            val outer = radius * 0.92f
            val inner = radius * if (major) 0.80f else 0.86f
            canvas.drawLine(
                cx + (inner * sin(angle)).toFloat(), cy - (inner * cos(angle)).toFloat(),
                cx + (outer * sin(angle)).toFloat(), cy - (outer * cos(angle)).toFloat(),
                tickPaint,
            )
        }

        calendar.timeInMillis = timeMillis
        val minutes = calendar.get(Calendar.MINUTE)
        val hours = calendar.get(Calendar.HOUR) + minutes / 60f
        drawHand(canvas, cx, cy, hours * DEGREES_PER_HOUR, radius * 0.5f, radius * 0.07f)
        drawHand(canvas, cx, cy, minutes * DEGREES_PER_TICK, radius * 0.74f, radius * 0.05f)
        canvas.drawCircle(cx, cy, radius * 0.06f, accentPaint)
    }

    /** Vẽ một kim từ tâm; 0 độ là hướng 12 giờ. */
    private fun drawHand(canvas: Canvas, cx: Float, cy: Float, degrees: Double, length: Float, width: Float) {
        val angle = Math.toRadians(degrees)
        handPaint.strokeWidth = width
        canvas.drawLine(cx, cy, cx + (length * sin(angle)).toFloat(), cy - (length * cos(angle)).toFloat(), handPaint)
    }

    private companion object {
        const val TICKS = 60
        const val DEGREES_PER_TICK = 6.0
        const val DEGREES_PER_HOUR = 30.0
    }
}
