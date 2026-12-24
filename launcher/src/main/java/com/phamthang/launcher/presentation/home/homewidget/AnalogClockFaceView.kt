package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Mặt đồng hồ kim tròn theo Figma: nền trắng, 60 vạch chia phút/giờ, số 1..12 đậm,
 * kim giờ/phút đen và kim giây cam chạy đúng từng giây khi widget đang hiển thị trên màn hình.
 */
class AnalogClockFaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_widget_clock_face)
    }
    private val majorTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_widget_clock_hand)
        strokeCap = Paint.Cap.ROUND
    }
    private val minorTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9CA3AF")
        strokeCap = Paint.Cap.ROUND
    }
    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_widget_clock_hand)
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_widget_clock_hand)
        strokeCap = Paint.Cap.ROUND
    }
    private val secondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_widget_clock_second)
        strokeCap = Paint.Cap.ROUND
    }
    /** Viền quanh mặt đồng hồ, chỉ có khi widget theo theme. */
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.TRANSPARENT
    }
    private val calendar = Calendar.getInstance()

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!shouldTick()) return
            val now = System.currentTimeMillis()
            timeMillis = now
            postDelayed(this, MILLIS_PER_SECOND - (now % MILLIS_PER_SECOND))
        }
    }

    /** Thời điểm đang hiện trên mặt đồng hồ. */
    var timeMillis: Long = System.currentTimeMillis()
        set(value) {
            field = value
            invalidate()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Đổi màu mặt đồng hồ theo theme. */
    fun applyColors(
        @ColorInt face: Int,
        @ColorInt border: Int,
        @ColorInt hand: Int,
        @ColorInt tick: Int,
        @ColorInt second: Int,
    ) {
        facePaint.color = face
        borderPaint.color = border
        numberPaint.color = hand
        handPaint.color = hand
        majorTickPaint.color = tick
        minorTickPaint.color = tick
        secondPaint.color = second
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateTicking()
    }

    override fun onDetachedFromWindow() {
        stopTicking()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateTicking()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateTicking()
    }

    private fun shouldTick(): Boolean =
        isAttachedToWindow && windowVisibility == VISIBLE && isShown

    private fun updateTicking() {
        removeCallbacks(tickRunnable)
        if (shouldTick()) {
            val now = System.currentTimeMillis()
            timeMillis = now
            postDelayed(tickRunnable, MILLIS_PER_SECOND - (now % MILLIS_PER_SECOND))
        }
    }

    private fun stopTicking() {
        removeCallbacks(tickRunnable)
    }

    override fun onDraw(canvas: Canvas) {
        val radius = min(width, height) / 2f
        if (radius <= 0f) return
        val cx = width / 2f
        val cy = height / 2f
        canvas.drawCircle(cx, cy, radius, facePaint)
        if (borderPaint.color != Color.TRANSPARENT) {
            borderPaint.strokeWidth = radius * 0.04f
            canvas.drawCircle(cx, cy, radius * 0.98f, borderPaint)
        }

        // 60 vạch chia phút/giờ quanh viền mặt đồng hồ.
        val outerR = radius * 0.94f
        majorTickPaint.strokeWidth = (radius * 0.028f).coerceAtLeast(1.5f)
        minorTickPaint.strokeWidth = (radius * 0.016f).coerceAtLeast(1f)
        for (tick in 0 until TOTAL_TICKS) {
            val isHour = tick % 5 == 0
            val innerR = radius * if (isHour) 0.84f else 0.88f
            val paint = if (isHour) majorTickPaint else minorTickPaint
            val angle = Math.toRadians(tick * DEGREES_PER_TICK)
            val sinA = sin(angle).toFloat()
            val cosA = cos(angle).toFloat()
            canvas.drawLine(
                cx + innerR * sinA,
                cy - innerR * cosA,
                cx + outerR * sinA,
                cy - outerR * cosA,
                paint,
            )
        }

        numberPaint.textSize = radius * 0.21f
        val textCenterOffset = -(numberPaint.descent() + numberPaint.ascent()) / 2f
        val numberRadius = radius * 0.68f
        for (hour in 1..12) {
            val angle = Math.toRadians(hour * DEGREES_PER_HOUR)
            val x = cx + (numberRadius * sin(angle)).toFloat()
            val y = cy - (numberRadius * cos(angle)).toFloat() + textCenterOffset
            canvas.drawText(hour.toString(), x, y, numberPaint)
        }

        calendar.timeInMillis = timeMillis
        val seconds = calendar.get(Calendar.SECOND)
        val minutes = calendar.get(Calendar.MINUTE) + seconds / 60f
        val hours = calendar.get(Calendar.HOUR) + minutes / 60f
        drawHand(canvas, cx, cy, hours * DEGREES_PER_HOUR, 0f, radius * 0.44f, radius * 0.068f, handPaint)
        drawHand(canvas, cx, cy, minutes * DEGREES_PER_TICK, 0f, radius * 0.68f, radius * 0.048f, handPaint)
        drawHand(
            canvas,
            cx,
            cy,
            seconds * DEGREES_PER_TICK,
            radius * 0.16f,
            radius * 0.78f,
            radius * 0.025f,
            secondPaint,
        )
        canvas.drawCircle(cx, cy, radius * 0.055f, secondPaint)
    }

    /** Vẽ một kim từ tâm (có thể có đuôi đối trọng [tailLength]); 0 độ là hướng 12 giờ. */
    private fun drawHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        degrees: Double,
        tailLength: Float,
        tipLength: Float,
        width: Float,
        paint: Paint,
    ) {
        val angle = Math.toRadians(degrees)
        val sinA = sin(angle).toFloat()
        val cosA = cos(angle).toFloat()
        paint.strokeWidth = width
        canvas.drawLine(
            cx - tailLength * sinA,
            cy + tailLength * cosA,
            cx + tipLength * sinA,
            cy - tipLength * cosA,
            paint,
        )
    }

    private companion object {
        const val TOTAL_TICKS = 60
        const val DEGREES_PER_TICK = 6.0
        const val DEGREES_PER_HOUR = 30.0
        const val MILLIS_PER_SECOND = 1000L
    }
}
