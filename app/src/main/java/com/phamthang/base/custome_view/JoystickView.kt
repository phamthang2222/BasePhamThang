package com.phamthang.base.custome_view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.min

/**
 * Custom Canvas virtual joystick for controlling a 3D model's horizontal movement.
 *
 * Emits normalized input:
 * - [x]: -1f (left) .. +1f (right)
 * - [y]: +1f (up / forward) .. -1f (down / backward)
 * - [strength]: 0f .. 1f
 */
class JoystickView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    fun interface OnJoystickMoveListener {
        fun onMove(x: Float, y: Float, strength: Float)
    }

    private val baseFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(90, 20, 24, 36)
        style = Paint.Style.FILL
    }

    private val baseStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(180, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(70, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val thumbFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 79, 195, 247)
        style = Paint.Style.FILL
    }

    private val thumbStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private var centerX = 0f
    private var centerY = 0f
    private var baseRadius = 0f
    private var thumbRadius = 0f
    private var thumbX = 0f
    private var thumbY = 0f

    private var listener: OnJoystickMoveListener? = null
    private val deadZone = 0.08f

    fun setOnJoystickMoveListener(listener: OnJoystickMoveListener?) {
        this.listener = listener
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        val minDim = min(w, h) / 2f
        thumbRadius = minDim * 0.32f
        baseRadius = (minDim - thumbRadius * 0.35f).coerceAtLeast(1f)
        resetThumb()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Outer base circle
        canvas.drawCircle(centerX, centerY, baseRadius, baseFillPaint)
        canvas.drawCircle(centerX, centerY, baseRadius, baseStrokePaint)

        // Subtle crosshair guide
        val crossLen = baseRadius * 0.55f
        canvas.drawLine(centerX - crossLen, centerY, centerX + crossLen, centerY, guidePaint)
        canvas.drawLine(centerX, centerY - crossLen, centerX, centerY + crossLen, guidePaint)

        // Draggable thumb
        canvas.drawCircle(thumbX, thumbY, thumbRadius, thumbFillPaint)
        canvas.drawCircle(thumbX, thumbY, thumbRadius, thumbStrokePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                updateThumb(event.x, event.y)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                resetThumb()
                listener?.onMove(0f, 0f, 0f)
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    private fun updateThumb(touchX: Float, touchY: Float) {
        val dx = touchX - centerX
        val dy = touchY - centerY
        val distance = hypot(dx, dy)
        val maxTravel = (baseRadius - thumbRadius * 0.4f).coerceAtLeast(1f)

        val clampedDistance = min(distance, maxTravel)
        val ratio = if (distance > 0f) clampedDistance / distance else 0f

        thumbX = centerX + dx * ratio
        thumbY = centerY + dy * ratio
        invalidate()

        val strength = (clampedDistance / maxTravel).coerceIn(0f, 1f)
        if (strength < deadZone) {
            listener?.onMove(0f, 0f, 0f)
            return
        }

        val normalizedX = ((thumbX - centerX) / maxTravel).coerceIn(-1f, 1f)
        // Invert screen Y so pushing UP produces +1f (forward away from camera)
        val normalizedY = (-(thumbY - centerY) / maxTravel).coerceIn(-1f, 1f)
        listener?.onMove(normalizedX, normalizedY, strength)
    }

    private fun resetThumb() {
        thumbX = centerX
        thumbY = centerY
        invalidate()
    }
}
