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
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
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
    private var maxScale = 6.0f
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

    private val hitFlashBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5252")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val hitFlashHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5252")
        style = Paint.Style.FILL
    }

    // Reusable geometry objects to avoid garbage collection churn in onDraw() and gestures
    private val reusableBodyPath = Path()
    private val reusableMeasurePath = Path()
    private val reusableHeadPath = Path()
    private val reusablePathMeasure = PathMeasure()
    private val reusablePos = FloatArray(2)
    private val reusableTan = FloatArray(2)
    private val reusableViewportPts = FloatArray(4)
    private val reusableTapPts = FloatArray(2)

    // Animation management
    private val activeAnimators = mutableSetOf<Animator>()
    private val perArrowAnimators = mutableMapOf<String, Animator>()
    private var cameraAnimator: ValueAnimator? = null
    private var hintPulseAnimator: ValueAnimator? = null
    private var hintPulseAlpha = 180

    private val exitInterpolator = AccelerateInterpolator(1.6f)
    private val cameraInterpolator = DecelerateInterpolator(1.8f)

    // Touch & Gestures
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
            cancelCameraAnimation()
            isScaling = true
            return true
        }

        override fun onScaleEnd(detector: ScaleGestureDetector) {
            isScaling = false
        }
    })

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean {
            cancelCameraAnimation()
            return true
        }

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
        if (currentLevel === level) {
            // Same level instance (e.g. score, lives, undo or hint updated):
            // preserve current camera zoom/pan and active animations!
            ensureHintPulseIfNeeded()
            invalidate()
            return
        }

        cancelAllAnimations()
        this.currentLevel = level
        recomputeBoardMetrics(width, height)
        ensureHintPulseIfNeeded()
        invalidate()
    }

    private fun recomputeBoardMetrics(w: Int, h: Int) {
        val level = currentLevel ?: return
        if (w <= 0 || h <= 0) return

        val padding = 40f
        val availableW = (w - padding * 2).coerceAtLeast(1f)
        val availableH = (h - padding * 2).coerceAtLeast(1f)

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

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        recomputeBoardMetrics(w, h)
    }

    private fun updateMatrix() {
        viewMatrix.reset()
        viewMatrix.postScale(scaleFactor, scaleFactor)
        viewMatrix.postTranslate(translateX, translateY)
        viewMatrix.invert(invertMatrix)

        reusableViewportPts[0] = 0f
        reusableViewportPts[1] = 0f
        reusableViewportPts[2] = width.toFloat()
        reusableViewportPts[3] = height.toFloat()
        invertMatrix.mapPoints(reusableViewportPts)
        visibleViewport.set(
            reusableViewportPts[0],
            reusableViewportPts[1],
            reusableViewportPts[2],
            reusableViewportPts[3]
        )

        onViewportChanged?.invoke(visibleViewport, boardRect)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        return true
    }

    private fun handleTap(screenX: Float, screenY: Float) {
        val level = currentLevel ?: return
        reusableTapPts[0] = screenX
        reusableTapPts[1] = screenY
        invertMatrix.mapPoints(reusableTapPts)

        val gridX = reusableTapPts[0] / baseCellSize
        val gridY = reusableTapPts[1] / baseCellSize
        val clickPoint = GamePoint(gridX, gridY)

        val clickedArrow = level.arrows
            .filter {
                it.state != ArrowState.EXITED &&
                    it.state != ArrowState.MOVING &&
                    it.state != ArrowState.BLOCKED_SHAKING
            }
            .minByOrNull { arrow ->
                distanceFromPointToArrow(clickPoint, arrow)
            }

        if (clickedArrow != null) {
            val dist = distanceFromPointToArrow(clickPoint, clickedArrow)
            if (dist <= 0.65f) {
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
        val t = max(
            0f,
            min(
                1f,
                ((p.x - seg.start.x) * (seg.end.x - seg.start.x) + (p.y - seg.start.y) * (seg.end.y - seg.start.y)) / (l * l)
            )
        )
        val proj = GamePoint(seg.start.x + t * (seg.end.x - seg.start.x), seg.start.y + t * (seg.end.y - seg.start.y))
        return p.distanceTo(proj)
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
        hitFlashBodyPaint.strokeWidth = strokeW

        for (arrow in level.arrows) {
            if (arrow.state == ArrowState.EXITED) continue
            drawArrow(canvas, arrow, strokeW)
        }

        canvas.restore()
    }

    private fun drawArrow(canvas: Canvas, arrow: Arrow, strokeW: Float) {
        if (arrow.points.size < 2) return

        var alpha = 255
        var headX: Float
        var headY: Float
        var headAngleDeg: Float

        val isSliding = arrow.state == ArrowState.MOVING || arrow.state == ArrowState.BLOCKED_SHAKING
        if (isSliding) {
            val bodyLenPx = arrow.totalPathLength() * baseCellSize
            if (bodyLenPx <= 0f) return

            val boardExitDist = max(boardRect.width(), boardRect.height()) * 1.25f
            val extensionLen: Float
            val slideDist: Float

            if (arrow.state == ArrowState.MOVING) {
                extensionLen = boardExitDist + bodyLenPx
                val eased = exitInterpolator.getInterpolation(arrow.exitProgress)
                slideDist = eased * extensionLen
                if (arrow.exitProgress > 0.55f) {
                    alpha = (((1f - arrow.exitProgress) / 0.45f).coerceIn(0f, 1f) * 255f).toInt()
                }
            } else {
                val bumpPx = arrow.blockedTargetDistance * baseCellSize
                extensionLen = bumpPx + baseCellSize
                slideDist = (arrow.shakeOffset * bumpPx).coerceIn(0f, extensionLen)
            }

            // Build trajectory: original polyline + straight exit ray along head direction
            reusableMeasurePath.reset()
            val first = arrow.points.first()
            reusableMeasurePath.moveTo(first.x * baseCellSize, first.y * baseCellSize)
            for (i in 1 until arrow.points.size) {
                val p = arrow.points[i]
                reusableMeasurePath.lineTo(p.x * baseCellSize, p.y * baseCellSize)
            }
            val head = arrow.headPoint
            reusableMeasurePath.lineTo(
                head.x * baseCellSize + arrow.direction.dx * extensionLen,
                head.y * baseCellSize + arrow.direction.dy * extensionLen
            )

            reusablePathMeasure.setPath(reusableMeasurePath, false)
            val totalMeasured = reusablePathMeasure.length
            val startDist = slideDist.coerceIn(0f, totalMeasured)
            val stopDist = (slideDist + bodyLenPx).coerceIn(startDist, totalMeasured)

            reusableBodyPath.reset()
            reusablePathMeasure.getSegment(startDist, stopDist, reusableBodyPath, true)
            reusablePathMeasure.getPosTan(stopDist, reusablePos, reusableTan)
            headX = reusablePos[0]
            headY = reusablePos[1]
            headAngleDeg = (atan2(reusableTan[1], reusableTan[0]) * 180.0 / PI).toFloat()
        } else {
            // Fast static path
            reusableBodyPath.reset()
            val first = arrow.points.first()
            reusableBodyPath.moveTo(first.x * baseCellSize, first.y * baseCellSize)
            for (i in 1 until arrow.points.size) {
                val p = arrow.points[i]
                reusableBodyPath.lineTo(p.x * baseCellSize, p.y * baseCellSize)
            }
            val head = arrow.headPoint
            headX = head.x * baseCellSize
            headY = head.y * baseCellSize
            headAngleDeg = arrow.direction.angleDeg
        }

        val color = arrow.colorInt
        arrowOutlinePaint.alpha = alpha
        outlineHeadPaint.alpha = alpha
        arrowBodyPaint.color = color
        arrowBodyPaint.alpha = alpha
        arrowHeadPaint.color = color
        arrowHeadPaint.alpha = alpha

        // Draw Hint Glow
        if (arrow.isGlowing && alpha > 0) {
            glowPaint.color = Color.argb((hintPulseAlpha * (alpha / 255f)).toInt(), 255, 235, 59)
            canvas.drawPath(reusableBodyPath, glowPaint)
        }

        // Draw Dark Outline & Main Body
        canvas.drawPath(reusableBodyPath, arrowOutlinePaint)
        canvas.drawPath(reusableBodyPath, arrowBodyPaint)

        // Draw Arrowhead aligned with current path tangent
        val headSize = strokeW * 2.0f
        drawArrowHead(canvas, headX, headY, headAngleDeg, headSize, arrowHeadPaint, outlineHeadPaint)

        // Draw red collision flash overlay if colliding
        if (arrow.hitFlashAlpha > 0.01f && alpha > 0) {
            val flashAlpha = (arrow.hitFlashAlpha * 215f * (alpha / 255f)).toInt().coerceIn(0, 255)
            hitFlashBodyPaint.alpha = flashAlpha
            hitFlashHeadPaint.alpha = flashAlpha
            canvas.drawPath(reusableBodyPath, hitFlashBodyPaint)
            drawArrowHead(canvas, headX, headY, headAngleDeg, headSize, hitFlashHeadPaint, null)
        }

        arrowOutlinePaint.alpha = 255
        outlineHeadPaint.alpha = 255
        arrowBodyPaint.alpha = 255
        arrowHeadPaint.alpha = 255
    }

    private fun drawArrowHead(
        canvas: Canvas,
        x: Float,
        y: Float,
        angleDeg: Float,
        headSize: Float,
        fillPaint: Paint,
        strokePaint: Paint?
    ) {
        val halfSize = headSize * 0.5f

        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angleDeg)

        reusableHeadPath.reset()
        reusableHeadPath.moveTo(halfSize * 0.9f, 0f)
        reusableHeadPath.lineTo(-halfSize * 0.55f, -halfSize * 0.75f)
        reusableHeadPath.lineTo(-halfSize * 0.15f, 0f)
        reusableHeadPath.lineTo(-halfSize * 0.55f, halfSize * 0.75f)
        reusableHeadPath.close()

        if (strokePaint != null) {
            canvas.drawPath(reusableHeadPath, strokePaint)
        }
        canvas.drawPath(reusableHeadPath, fillPaint)

        canvas.restore()
    }

    /**
     * Smoothly pans/zooms the camera to frame a hinted arrow when pan & zoom is enabled.
     */
    fun focusOnArrow(arrow: Arrow) {
        ensureHintPulseIfNeeded()
        if (currentLevel?.allowPanZoom != true || width <= 0 || height <= 0 || arrow.points.isEmpty()) {
            invalidate()
            return
        }

        // Compute midpoint biased toward the head so the exit direction is clear
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in arrow.points) {
            minX = min(minX, p.x)
            maxX = max(maxX, p.x)
            minY = min(minY, p.y)
            maxY = max(maxY, p.y)
        }
        val focusWorldX = ((minX + maxX) * 0.5f * 0.4f + arrow.headPoint.x * 0.6f) * baseCellSize
        val focusWorldY = ((minY + maxY) * 0.5f * 0.4f + arrow.headPoint.y * 0.6f) * baseCellSize

        val marginX = visibleViewport.width() * 0.2f
        val marginY = visibleViewport.height() * 0.2f
        val isComfortablyVisible = focusWorldX in (visibleViewport.left + marginX)..(visibleViewport.right - marginX) &&
            focusWorldY in (visibleViewport.top + marginY)..(visibleViewport.bottom - marginY)

        val targetScale = if (scaleFactor < 1.55f) min(maxScale, 1.85f) else scaleFactor
        if (isComfortablyVisible && abs(targetScale - scaleFactor) < 0.05f) {
            invalidate()
            return
        }

        val startScale = scaleFactor
        val startTx = translateX
        val startTy = translateY
        val endTx = width * 0.5f - focusWorldX * targetScale
        val endTy = height * 0.5f - focusWorldY * targetScale

        cancelCameraAnimation()
        cameraAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 380
            interpolator = cameraInterpolator
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                scaleFactor = startScale + (targetScale - startScale) * t
                translateX = startTx + (endTx - startTx) * t
                translateY = startTy + (endTy - startTy) * t
                updateMatrix()
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (cameraAnimator === animation) cameraAnimator = null
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (cameraAnimator === animation) cameraAnimator = null
                }
            })
            start()
        }
    }

    /**
     * Animate arrow slithering smoothly along its bends and exiting off the board.
     */
    fun animateExit(arrow: Arrow, onComplete: () -> Unit) {
        perArrowAnimators[arrow.id]?.cancel()
        arrow.state = ArrowState.MOVING
        arrow.exitProgress = 0f
        arrow.hitFlashAlpha = 0f
        ensureHintPulseIfNeeded()

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 460
            addUpdateListener { anim ->
                if (arrow.state != ArrowState.MOVING) {
                    anim.cancel()
                    return@addUpdateListener
                }
                arrow.exitProgress = anim.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    activeAnimators.remove(animation)
                    perArrowAnimators.remove(arrow.id)
                    if (arrow.state == ArrowState.MOVING) {
                        arrow.state = ArrowState.EXITED
                        arrow.exitProgress = 1f
                        invalidate()
                        onComplete()
                    }
                }

                override fun onAnimationCancel(animation: Animator) {
                    activeAnimators.remove(animation)
                    perArrowAnimators.remove(arrow.id)
                }
            })
        }
        activeAnimators.add(animator)
        perArrowAnimators[arrow.id] = animator
        animator.start()
    }

    /**
     * Animate arrow slithering up to the exact obstacle, flashing red on impact, and bouncing back.
     */
    fun animateBlocked(
        arrow: Arrow,
        blockingArrow: Arrow? = null,
        distanceToObstacle: Float = 0.9f
    ) {
        perArrowAnimators[arrow.id]?.cancel()
        arrow.state = ArrowState.BLOCKED_SHAKING
        arrow.blockedTargetDistance = (distanceToObstacle - 0.55f).coerceIn(0.14f, 3.0f)
        arrow.shakeOffset = 0f
        arrow.hitFlashAlpha = 0f

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 440
            addUpdateListener { anim ->
                if (arrow.state != ArrowState.BLOCKED_SHAKING) {
                    anim.cancel()
                    return@addUpdateListener
                }
                val t = anim.animatedValue as Float
                // 0..0.35: quick lunge to hit obstacle; 0.35..1.0: damped spring recoil back to 0
                arrow.shakeOffset = when {
                    t < 0.35f -> {
                        val u = t / 0.35f
                        1f - (1f - u) * (1f - u)
                    }
                    t < 0.65f -> {
                        val u = (t - 0.35f) / 0.30f
                        1f - 0.85f * u
                    }
                    t < 0.82f -> {
                        val u = (t - 0.65f) / 0.17f
                        0.15f + 0.14f * sin(u * PI).toFloat()
                    }
                    else -> {
                        val u = (t - 0.82f) / 0.18f
                        0.15f * (1f - u)
                    }
                }

                // Flash peaks at impact (t = 0.35) and fades out smoothly
                val flash = when {
                    t < 0.20f -> 0f
                    t < 0.35f -> (t - 0.20f) / 0.15f
                    else -> (1f - (t - 0.35f) / 0.65f).coerceIn(0f, 1f)
                }
                arrow.hitFlashAlpha = flash
                if (blockingArrow != null && blockingArrow !== arrow && blockingArrow.state != ArrowState.EXITED) {
                    blockingArrow.hitFlashAlpha = flash
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    activeAnimators.remove(animation)
                    perArrowAnimators.remove(arrow.id)
                    if (arrow.state == ArrowState.BLOCKED_SHAKING) {
                        arrow.state = ArrowState.IDLE
                    }
                    arrow.shakeOffset = 0f
                    arrow.hitFlashAlpha = 0f
                    if (blockingArrow != null && blockingArrow !== arrow) {
                        blockingArrow.hitFlashAlpha = 0f
                    }
                    invalidate()
                }

                override fun onAnimationCancel(animation: Animator) {
                    activeAnimators.remove(animation)
                    perArrowAnimators.remove(arrow.id)
                    if (arrow.state == ArrowState.BLOCKED_SHAKING) {
                        arrow.state = ArrowState.IDLE
                    }
                    arrow.shakeOffset = 0f
                    arrow.hitFlashAlpha = 0f
                    if (blockingArrow != null && blockingArrow !== arrow) {
                        blockingArrow.hitFlashAlpha = 0f
                    }
                }
            })
        }
        activeAnimators.add(animator)
        perArrowAnimators[arrow.id] = animator
        animator.start()
    }

    private fun ensureHintPulseIfNeeded() {
        val hasGlowing = currentLevel?.arrows?.any {
            it.isGlowing && it.state != ArrowState.EXITED
        } == true

        if (hasGlowing && hintPulseAnimator == null) {
            hintPulseAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
                duration = 1200
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { anim ->
                    val phase = anim.animatedValue as Float
                    hintPulseAlpha = (120 + 100 * (0.5f + 0.5f * sin(phase))).toInt().coerceIn(80, 235)
                    invalidate()
                }
                start()
            }
        } else if (!hasGlowing && hintPulseAnimator != null) {
            hintPulseAnimator?.cancel()
            hintPulseAnimator = null
        }
    }

    private fun cancelCameraAnimation() {
        cameraAnimator?.cancel()
        cameraAnimator = null
    }

    private fun cancelAllAnimations() {
        cancelCameraAnimation()
        hintPulseAnimator?.cancel()
        hintPulseAnimator = null
        activeAnimators.toList().forEach { it.cancel() }
        activeAnimators.clear()
        perArrowAnimators.clear()
    }

    override fun onDetachedFromWindow() {
        cancelAllAnimations()
        super.onDetachedFromWindow()
    }
}
