package com.phamthang.base.ui.feature.game.view

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.phamthang.base.ui.feature.game.model.Arrow
import com.phamthang.base.ui.feature.game.model.ArrowState
import com.phamthang.base.ui.feature.game.model.LevelModel
import kotlin.math.max
import kotlin.math.min

class MinimapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentLevel: LevelModel? = null
    private val viewportRect = RectF()
    private val boardRect = RectF()

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1C2344")
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B487A")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val viewportIndicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }

    // Reusable objects to eliminate GC allocations during onDraw()
    private val reusablePath = Path()
    private val reusableBounds = RectF()
    private val reusableVpBox = RectF()

    fun setLevel(level: LevelModel) {
        this.currentLevel = level
        invalidate()
    }

    fun updateViewport(viewport: RectF, board: RectF) {
        viewportRect.set(viewport)
        boardRect.set(board)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val level = currentLevel ?: return

        val w = width.toFloat()
        val h = height.toFloat()
        val corner = 18f

        // Draw card background
        reusableBounds.set(2f, 2f, w - 2f, h - 2f)
        canvas.drawRoundRect(reusableBounds, corner, corner, bgPaint)
        canvas.drawRoundRect(reusableBounds, corner, corner, borderPaint)

        if (boardRect.width() <= 0f || boardRect.height() <= 0f) return

        val padding = 12f
        val mapAvailableW = w - padding * 2
        val mapAvailableH = h - padding * 2

        val scale = min(mapAvailableW / boardRect.width(), mapAvailableH / boardRect.height())
        val offsetX = padding + (mapAvailableW - boardRect.width() * scale) / 2f
        val offsetY = padding + (mapAvailableH - boardRect.height() * scale) / 2f

        // Draw simplified arrows
        arrowPaint.strokeWidth = max(2f, 14f * scale)
        for (arrow in level.arrows) {
            if (arrow.state == ArrowState.EXITED) continue
            if (arrow.points.size < 2) continue

            reusablePath.reset()
            val first = arrow.points.first()
            val sx = offsetX + (first.x / level.gridWidth) * boardRect.width() * scale
            val sy = offsetY + (first.y / level.gridHeight) * boardRect.height() * scale
            reusablePath.moveTo(sx, sy)

            for (i in 1 until arrow.points.size) {
                val p = arrow.points[i]
                val px = offsetX + (p.x / level.gridWidth) * boardRect.width() * scale
                val py = offsetY + (p.y / level.gridHeight) * boardRect.height() * scale
                reusablePath.lineTo(px, py)
            }

            arrowPaint.color = arrow.colorInt
            canvas.drawPath(reusablePath, arrowPaint)
        }

        // Draw camera viewport box
        val vx1 = (offsetX + (viewportRect.left - boardRect.left) * scale).coerceIn(2f, w - 2f)
        val vy1 = (offsetY + (viewportRect.top - boardRect.top) * scale).coerceIn(2f, h - 2f)
        val vx2 = (offsetX + (viewportRect.right - boardRect.left) * scale).coerceIn(2f, w - 2f)
        val vy2 = (offsetY + (viewportRect.bottom - boardRect.top) * scale).coerceIn(2f, h - 2f)

        if (vx2 > vx1 && vy2 > vy1) {
            reusableVpBox.set(vx1, vy1, vx2, vy2)
            canvas.drawRoundRect(reusableVpBox, 6f, 6f, viewportIndicatorPaint)
        }
    }
}
