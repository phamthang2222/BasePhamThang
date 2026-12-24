package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import kotlin.math.min

/** Vòng phần trăm pin: xanh khi đủ pin hoặc đang sạc, đỏ khi dưới [LOW_LEVEL]%. */
class BatteryRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.launcher_widget_ring_track)
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val okColor = ContextCompat.getColor(context, R.color.launcher_widget_ring_ok)
    private val lowColor = ContextCompat.getColor(context, R.color.launcher_widget_ring_low)
    private val bounds = RectF()
    private var level = 0
    private var charging = false

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Đặt phần trăm pin (0–100) và trạng thái sạc. */
    fun setLevel(level: Int, charging: Boolean) {
        if (level == this.level && charging == this.charging) return
        this.level = level.coerceIn(0, MAX_LEVEL)
        this.charging = charging
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        val stroke = size * STROKE_RATIO
        trackPaint.strokeWidth = stroke
        progressPaint.strokeWidth = stroke
        progressPaint.color = if (charging || level > LOW_LEVEL) okColor else lowColor
        val left = (width - size) / 2f + stroke / 2f
        val top = (height - size) / 2f + stroke / 2f
        bounds.set(left, top, left + size - stroke, top + size - stroke)
        canvas.drawArc(bounds, 0f, FULL_CIRCLE, false, trackPaint)
        canvas.drawArc(bounds, START_ANGLE, FULL_CIRCLE * level / MAX_LEVEL, false, progressPaint)
    }

    private companion object {
        const val MAX_LEVEL = 100
        const val LOW_LEVEL = 20
        const val STROKE_RATIO = 0.09f
        const val START_ANGLE = -90f
        const val FULL_CIRCLE = 360f
    }
}
