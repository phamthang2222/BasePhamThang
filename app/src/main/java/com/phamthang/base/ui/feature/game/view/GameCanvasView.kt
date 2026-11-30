package com.phamthang.base.ui.feature.game.view

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.animation.OvershootInterpolator
import com.phamthang.base.ui.feature.game.model.Arrow
import com.phamthang.base.ui.feature.game.model.ArrowSegment
import com.phamthang.base.ui.feature.game.model.ArrowState
import com.phamthang.base.ui.feature.game.model.Direction
import com.phamthang.base.ui.feature.game.model.GamePoint
import com.phamthang.base.ui.feature.game.model.LevelModel
import kotlin.math.*

class GameCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentLevel: LevelModel? = null

    // Callbacks
    var onArrowClicked: ((Arrow) -> Unit)? = null
    var onViewportChanged: ((viewport: RectF, boardRect: RectF) -> Unit)? = null

    // Transform Matrix for Pan & Zoom
    private val viewMatrix = Matrix()
    private val invertMatrix = Matrix()

    private var scaleFactor = 1.0f
    private var minScale = 0.5f
    private var maxScale = 4.0f
    private var translateX = 0f
    private var translateY = 0f

    private var baseCellSize = 60f
    private val boardRect = RectF()
    private val visibleViewport = RectF()

    // Paints
    private val boardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#151B38")
        style = Paint.Style.FILL
    }

    private val boardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#252E58")
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private val arrowOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0D1326")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val arrowBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val arrowHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val outlineHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.parseColor("#0D1326")
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.YELLOW
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    // Reusable geometry objects to avoid garbage collection churn in onDraw()
    private val reusableBodyPath = Path()
    private val reusableHeadPath = Path()

    // Touch & Gestures
    private var isDragging = false
    private var isScaling = false

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            if (currentLevel?.allowPanZoom != true) return false
            val scale = detector.scaleFactor
            val focusX = detector.focusX
            val focusY = detector.focusY

            val newScale = (scaleFactor * scale).coerceIn(minScale, maxScale)
            val actualFactor = newScale / scaleFactor
            scaleFactor = newScale

            translateX = focusX - (focusX - translateX) * actualFactor
            translateY = focusY - (focusY - translateY) * actualFactor

            updateMatrix()
            invalidate()
            return true
        }

        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            isScaling = true
            return true
        }

        override fun onScaleEnd(detector: ScaleGestureDetector) {
            isScaling = false
        }
    })

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
            if (currentLevel?.allowPanZoom != true || isScaling) return false
            translateX -= distanceX
            translateY -= distanceY
            updateMatrix()
            invalidate()
            return true
        }

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            handleTap(e.x, e.y)
            return true
        }
    })

    fun setLevel(level: LevelModel) {
        this.currentLevel = level
        resetCamera()
        invalidate()
    }

    private fun resetCamera() {
        scaleFactor = 1.0f
        translateX = 0f
        translateY = 0f
        updateMatrix()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val level = currentLevel ?: return

        val padding = 40f
        val availableW = w - padding * 2
        val availableH = h - padding * 2

        baseCellSize = min(availableW / level.gridWidth, availableH / level.gridHeight)
        val levelPixelW = level.gridWidth * baseCellSize
        val levelPixelH = level.gridHeight * baseCellSize

        boardRect.set(0f, 0f, levelPixelW, levelPixelH)

        // Center on screen initially
        scaleFactor = 1.0f
        translateX = (w - levelPixelW) / 2f
        translateY = (h - levelPixelH) / 2f

        updateMatrix()
    }

    private fun updateMatrix() {
        viewMatrix.reset()
        viewMatrix.postScale(scaleFactor, scaleFactor)
        viewMatrix.postTranslate(translateX, translateY)
        viewMatrix.invert(invertMatrix)

        // Calculate visible viewport in world coordinates
        val points = floatArrayOf(
            0f, 0f,
            width.toFloat(), height.toFloat()
        )
        invertMatrix.mapPoints(points)
        visibleViewport.set(points[0], points[1], points[2], points[3])

        onViewportChanged?.invoke(visibleViewport, boardRect)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        return true
    }

    private fun handleTap(screenX: Float, screenY: Float) {
        val level = currentLevel ?: return
        val worldPoint = screenToWorld(screenX, screenY)

        val gridX = worldPoint.x / baseCellSize
        val gridY = worldPoint.y / baseCellSize
        val clickPoint = GamePoint(gridX, gridY)

        // Find clicked active arrow
        val clickedArrow = level.arrows
            .filter { it.state != ArrowState.EXITED && it.state != ArrowState.MOVING }
            .minByOrNull { arrow ->
                distanceFromPointToArrow(clickPoint, arrow)
            }

        if (clickedArrow != null) {
            val dist = distanceFromPointToArrow(clickPoint, clickedArrow)
            if (dist <= 0.65f) { // Tolerance in grid units
                onArrowClicked?.invoke(clickedArrow)
            }
        }
    }

    private fun distanceFromPointToArrow(p: GamePoint, arrow: Arrow): Float {
        var minDist = Float.MAX_VALUE
        for (seg in arrow.getSegments()) {
            val d = distPointToSegment(p, seg)
            if (d < minDist) minDist = d
        }
        return minDist
    }

    private fun distPointToSegment(p: GamePoint, seg: ArrowSegment): Float {
        val l = seg.start.distanceTo(seg.end)
        if (l == 0f) return p.distanceTo(seg.start)
        val t = max(0f, min(1f, ((p.x - seg.start.x) * (seg.end.x - seg.start.x) + (p.y - seg.start.y) * (seg.end.y - seg.start.y)) / (l * l)))
        val proj = GamePoint(seg.start.x + t * (seg.end.x - seg.start.x), seg.start.y + t * (seg.end.y - seg.start.y))
        return p.distanceTo(proj)
    }

    private fun screenToWorld(sx: Float, sy: Float): PointF {
        val pts = floatArrayOf(sx, sy)
        invertMatrix.mapPoints(pts)
        return PointF(pts[0], pts[1])
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val level = currentLevel ?: return

        canvas.save()
        canvas.concat(viewMatrix)

        // 1. Draw Game Zone Background Card
        val cornerRadius = 32f
        canvas.drawRoundRect(boardRect, cornerRadius, cornerRadius, boardBgPaint)
        canvas.drawRoundRect(boardRect, cornerRadius, cornerRadius, boardBorderPaint)

        // 2. Draw Arrows
        val strokeW = baseCellSize * 0.42f
        val outlineW = strokeW + 5f

        arrowOutlinePaint.strokeWidth = outlineW
        arrowBodyPaint.strokeWidth = strokeW
        glowPaint.strokeWidth = outlineW + 10f

        for (arrow in level.arrows) {
            if (arrow.state == ArrowState.EXITED) continue
            drawArrow(canvas, arrow, strokeW)
        }

        canvas.restore()
    }

    private fun drawArrow(canvas: Canvas, arrow: Arrow, strokeW: Float) {
        if (arrow.points.size < 2) return

        // Compute offset if moving or shaking
        var offsetX = 0f
        var offsetY = 0f

        if (arrow.state == ArrowState.MOVING) {
            val travelDist = arrow.exitProgress * max(boardRect.width(), boardRect.height()) * 1.5f
            offsetX = arrow.direction.dx * travelDist
            offsetY = arrow.direction.dy * travelDist
        } else if (arrow.state == ArrowState.BLOCKED_SHAKING) {
            val shakeDist = arrow.shakeOffset * (baseCellSize * 0.35f)
            offsetX = arrow.direction.dx * shakeDist
            offsetY = arrow.direction.dy * shakeDist
        }

        reusableBodyPath.reset()
        val first = arrow.points.first()
        reusableBodyPath.moveTo(first.x * baseCellSize + offsetX, first.y * baseCellSize + offsetY)

        for (i in 1 until arrow.points.size) {
            val p = arrow.points[i]
            reusableBodyPath.lineTo(p.x * baseCellSize + offsetX, p.y * baseCellSize + offsetY)
        }

        val color = arrow.colorInt
        arrowBodyPaint.color = color
        arrowHeadPaint.color = color

        // Draw Hint Glow
        if (arrow.isGlowing) {
            glowPaint.color = Color.argb(180, 255, 235, 59)
            canvas.drawPath(reusableBodyPath, glowPaint)
        }

        // Draw Dark Outline
        canvas.drawPath(reusableBodyPath, arrowOutlinePaint)

        // Draw Main Body
        canvas.drawPath(reusableBodyPath, arrowBodyPaint)

        // Draw Arrowhead
        val head = arrow.headPoint
        val hx = head.x * baseCellSize + offsetX
        val hy = head.y * baseCellSize + offsetY
        drawArrowHead(canvas, hx, hy, arrow.direction, strokeW * 2.0f, color)
    }

    private fun drawArrowHead(canvas: Canvas, x: Float, y: Float, dir: Direction, headSize: Float, color: Int) {
        val halfSize = headSize * 0.5f

        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(dir.angleDeg)

        reusableHeadPath.reset()
        reusableHeadPath.moveTo(halfSize * 0.9f, 0f)
        reusableHeadPath.lineTo(-halfSize * 0.55f, -halfSize * 0.75f)
        reusableHeadPath.lineTo(-halfSize * 0.15f, 0f)
        reusableHeadPath.lineTo(-halfSize * 0.55f, halfSize * 0.75f)
        reusableHeadPath.close()

        // Outline
        canvas.drawPath(reusableHeadPath, outlineHeadPaint)

        // Fill
        arrowHeadPaint.color = color
        canvas.drawPath(reusableHeadPath, arrowHeadPaint)

        canvas.restore()
    }

    /**
     * Animate arrow exiting screen freely.
     */
    fun animateExit(arrow: Arrow, onComplete: () -> Unit) {
        arrow.state = ArrowState.MOVING
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 380
            addUpdateListener {
                arrow.exitProgress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    arrow.state = ArrowState.EXITED
                    invalidate()
                    onComplete()
                }
            })
        }
        animator.start()
    }

    /**
     * Animate arrow bumping into obstacle and shaking back.
     */
    fun animateBlocked(arrow: Arrow) {
        arrow.state = ArrowState.BLOCKED_SHAKING
        val animator = ValueAnimator.ofFloat(0f, 1f, -0.6f, 0.4f, -0.2f, 0f).apply {
            duration = 350
            interpolator = OvershootInterpolator()
            addUpdateListener {
                arrow.shakeOffset = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    arrow.state = ArrowState.IDLE
                    arrow.shakeOffset = 0f
                    invalidate()
                }
            })
        }
        animator.start()
    }
}
