package com.phamthang.base.ui.feature.home.framgent_home.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/**
 * Draws a subtle glowing dashed connector curve linking the 5 level nodes on a SagaSegment
 * and connecting seamlessly to the top/bottom midpoint (0.5w) of adjacent segments.
 */
class SagaPathOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var showBottomTail: Boolean = true
    var showTopHead: Boolean = true

    private var bottomGlowColor: Int = Color.argb(95, 0, 229, 255)
    private var topGlowColor: Int = Color.argb(95, 0, 229, 255)
    private var bottomDashColor: Int = Color.argb(200, 224, 247, 250)
    private var topDashColor: Int = Color.argb(200, 224, 247, 250)

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bottomGlowColor
        style = Paint.Style.STROKE
        strokeWidth = 14f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bottomDashColor
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
        strokeCap = Paint.Cap.ROUND
        pathEffect = DashPathEffect(floatArrayOf(18f, 16f), 0f)
    }

    private val path = Path()

    fun setBiomeGradient(
        bottomGlowColor: Int,
        topGlowColor: Int,
        bottomDashColor: Int,
        topDashColor: Int
    ) {
        this.bottomGlowColor = bottomGlowColor
        this.topGlowColor = topGlowColor
        this.bottomDashColor = bottomDashColor
        this.topDashColor = topDashColor
        applyShaders(height)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyShaders(h)
    }

    private fun applyShaders(h: Int) {
        if (h <= 0) return
        val heightF = h.toFloat()
        glowPaint.shader = LinearGradient(
            0f,
            heightF,
            0f,
            0f,
            bottomGlowColor,
            topGlowColor,
            Shader.TileMode.CLAMP
        )
        dashPaint.shader = LinearGradient(
            0f,
            heightF,
            0f,
            0f,
            bottomDashColor,
            topDashColor,
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Node normalized centers matching item_saga_segment.xml bias coordinates
        val n1x = w * 0.44f
        val n1y = h * 0.88f
        val n2x = w * 0.34f
        val n2y = h * 0.69f
        val n3x = w * 0.50f
        val n3y = h * 0.50f
        val n4x = w * 0.66f
        val n4y = h * 0.31f
        val n5x = w * 0.54f
        val n5y = h * 0.12f

        path.reset()
        if (showBottomTail) {
            path.moveTo(w * 0.50f, h)
            path.quadTo(w * 0.48f, h * 0.94f, n1x, n1y)
        } else {
            path.moveTo(n1x, n1y)
        }

        path.cubicTo(n1x - w * 0.04f, h * 0.81f, n2x - w * 0.02f, h * 0.76f, n2x, n2y)
        path.cubicTo(n2x + w * 0.03f, h * 0.61f, n3x - w * 0.06f, h * 0.57f, n3x, n3y)
        path.cubicTo(n3x + w * 0.06f, h * 0.43f, n4x - w * 0.03f, h * 0.39f, n4x, n4y)
        path.cubicTo(n4x + w * 0.02f, h * 0.24f, n5x + w * 0.04f, h * 0.19f, n5x, n5y)

        if (showTopHead) {
            path.quadTo(w * 0.51f, h * 0.06f, w * 0.50f, 0f)
        }

        canvas.drawPath(path, glowPaint)
        canvas.drawPath(path, dashPaint)
    }
}
