package com.phamthang.base.custome_view.view_game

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
import com.phamthang.base.model.game.Arrow
import com.phamthang.base.model.game.ArrowSegment
import com.phamthang.base.model.game.ArrowSpeed
import com.phamthang.base.model.game.ArrowState
import com.phamthang.base.model.game.ExitEffectTheme
import com.phamthang.base.model.game.GamePoint
import com.phamthang.base.model.game.LevelModel
import java.util.EnumMap
import kotlin.math.*
import kotlin.random.Random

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

    private val arrowExtrusionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val arrowHeadExtrusionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val arrowBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val arrowHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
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

    private val sparkleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val sparkleCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val sparkleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    // Reusable geometry objects to avoid garbage collection churn in onDraw() and gestures
    private val reusableBodyPath = Path()
    private val reusableMeasurePath = Path()
    private val reusableHeadPath = Path()
    private val reusableStarPath = Path()
    private val reusableBoardClipPath = Path()
    private val reusablePathMeasure = PathMeasure()
    private val reusablePos = FloatArray(2)
    private val reusableTan = FloatArray(2)
    private val reusableViewportPts = FloatArray(4)
    private val reusableTapPts = FloatArray(2)

    // Pre-allocated Sparkle / Holiday / Super VFX Pools (zero allocation during gameplay)
    private class SparkleParticle {
        var active = false
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var gravityY = 0f
        var swirlSpeed = 0f
        var ageMs = 0f
        var lifetimeMs = 520f
        var baseSize = 10f
        var rotationDeg = 0f
        var rotationSpeedDeg = 0f
        var color = Color.WHITE
        var shapeType = SHAPE_STAR
    }

    private class RingEffect {
        var active = false
        var x = 0f
        var y = 0f
        var startRadius = 0f
        var endRadius = 100f
        var ageMs = 0f
        var lifetimeMs = 460f
        var strokeWidth = 5f
        var color = Color.WHITE
        var secondaryColor = Color.WHITE
        var isDoubleRing = false
    }

    private class LightningArc {
        var active = false
        var pointCount = 0
        val xs = FloatArray(8)
        val ys = FloatArray(8)
        var hasBranch = false
        var branchStartIdx = 2
        val branchXs = FloatArray(4)
        val branchYs = FloatArray(4)
        var jitterTimerMs = 0f
        var ageMs = 0f
        var lifetimeMs = 280f
        var color = Color.CYAN
        var glowColor = Color.MAGENTA
        var strokeWidth = 4f
    }

    private companion object {
        const val SHAPE_STAR = 0
        const val SHAPE_BOKEH = 1
        const val SHAPE_HEART = 2
        const val SHAPE_SNOWFLAKE = 3
        const val SHAPE_FIREWORK_STREAK = 4
        const val SHAPE_BLOSSOM = 5
        const val SHAPE_BAT = 6
        const val SHAPE_MAPLE_LEAF = 7
        const val SHAPE_CLOVER = 8
        const val SHAPE_CRESCENT = 9
        const val SHAPE_LIGHTNING_SPARK = 10
        const val SHAPE_FLAME = 11
        const val SHAPE_STAR_8 = 12
        const val SHAPE_DIAMOND = 13
        const val SHAPE_FEATHER = 14
        const val SHAPE_METEOR = 15
    }

    private var isViewAttached = false
    private var exitSparkleEnabled = true
    private var exitEffectTheme: ExitEffectTheme = ExitEffectTheme.SPARKLE
    private val themeColorCache = EnumMap<ExitEffectTheme, IntArray>(ExitEffectTheme::class.java)
    private val superOverlayRenderer = SuperEffectOverlayRenderer()

    private val sparklePool = Array(240) { SparkleParticle() }
    private var activeSparkleCount = 0
    private var nextOverwriteIndex = 0

    private val ringPool = Array(20) { RingEffect() }
    private var activeRingCount = 0
    private var nextRingOverwriteIndex = 0

    private val lightningPool = Array(24) { LightningArc() }
    private var activeArcCount = 0
    private var nextArcOverwriteIndex = 0

    private var particleAnimator: ValueAnimator? = null
    private var lastParticleFrameNanos = 0L
    private val sparkleRandom = Random.Default

    // Animation management
    private var arrowSpeed: ArrowSpeed = ArrowSpeed.NORMAL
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
            if ((currentLevel?.allowPanZoom != true && scaleFactor <= 1.02f) || isScaling) return false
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

    fun setArrowSpeed(speed: ArrowSpeed) {
        this.arrowSpeed = speed
    }

    fun setExitSparkleEnabled(enabled: Boolean) {
        this.exitSparkleEnabled = enabled
        if (!enabled) {
            clearSparkles()
            invalidate()
        } else if (isAmbientActive()) {
            ensureParticleLoopRunning()
        }
    }

    fun setExitEffectTheme(theme: ExitEffectTheme) {
        this.exitEffectTheme = theme
        if (isAmbientActive()) {
            ensureParticleLoopRunning()
        }
    }

    private fun isAmbientActive(): Boolean {
        return isViewAttached && exitSparkleEnabled && exitEffectTheme.isSuper
    }

    private fun getThemeColors(theme: ExitEffectTheme): IntArray {
        return themeColorCache.getOrPut(theme) {
            IntArray(theme.palette.size) { index ->
                try {
                    Color.parseColor(theme.palette[index])
                } catch (_: Exception) {
                    Color.WHITE
                }
            }
        }
    }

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
        if (isAmbientActive()) {
            ensureParticleLoopRunning()
        }
        invalidate()
    }

    private fun recomputeBoardMetrics(w: Int, h: Int) {
        val level = currentLevel ?: return
        if (w <= 0 || h <= 0) return

        val padding = 40f
        val availableW = (w - padding * 2).coerceAtLeast(1f)
        val availableH = (h - padding * 2).coerceAtLeast(1f)

        baseCellSize = min(availableW / level.gridWidth, availableH / level.gridHeight)
        updateArrowPathEffects()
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

        // 1b. Draw Super Effect Background Ambiance (behind arrows, clipped to board)
        if (isAmbientActive()) {
            canvas.save()
            reusableBoardClipPath.reset()
            reusableBoardClipPath.addRoundRect(boardRect, cornerRadius, cornerRadius, Path.Direction.CW)
            canvas.clipPath(reusableBoardClipPath)
            superOverlayRenderer.drawBackground(canvas, boardRect, exitEffectTheme)
            canvas.restore()
        }

        canvas.drawRoundRect(boardRect, cornerRadius, cornerRadius, boardBorderPaint)

        // 2. Draw 1-Layer 3D Extrusion Arrows with Viewport Culling
        val strokeW = baseCellSize * 0.42f
        arrowExtrusionPaint.strokeWidth = strokeW
        arrowBodyPaint.strokeWidth = strokeW
        glowPaint.strokeWidth = strokeW + 14f
        hitFlashBodyPaint.strokeWidth = strokeW

        val cullViewport = scaleFactor > 1.05f
        for (arrow in level.arrows) {
            if (arrow.state == ArrowState.EXITED) continue
            if (cullViewport && arrow.state == ArrowState.IDLE && !isArrowVisibleInViewport(arrow)) {
                continue
            }
            drawArrow(canvas, arrow, strokeW)
        }

        // 3. Draw Exit Effects (Rings -> Super Burst Overlays -> Particles -> Lightning Arcs)
        if (activeRingCount > 0) {
            drawRingEffects(canvas)
        }
        if (superOverlayRenderer.hasActiveOverlays()) {
            superOverlayRenderer.drawWorldOverlays(canvas)
        }
        if (activeSparkleCount > 0) {
            drawSparkleParticles(canvas)
        }
        if (activeArcCount > 0) {
            drawLightningArcs(canvas)
        }

        canvas.restore()
    }

    private fun updateArrowPathEffects() {
        val bodyRadius = (baseCellSize * 0.28f).coerceAtLeast(4f)
        val headRadius = (baseCellSize * 0.14f).coerceAtLeast(2.5f)
        val bodyCornerEffect = CornerPathEffect(bodyRadius)
        val headCornerEffect = CornerPathEffect(headRadius)

        arrowExtrusionPaint.pathEffect = bodyCornerEffect
        arrowBodyPaint.pathEffect = bodyCornerEffect
        glowPaint.pathEffect = bodyCornerEffect
        hitFlashBodyPaint.pathEffect = bodyCornerEffect

        arrowHeadExtrusionPaint.pathEffect = headCornerEffect
        arrowHeadPaint.pathEffect = headCornerEffect
        hitFlashHeadPaint.pathEffect = headCornerEffect
    }

    private fun isArrowVisibleInViewport(arrow: Arrow): Boolean {
        if (arrow.points.isEmpty()) return false
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in arrow.points) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        val margin = baseCellSize * 1.5f
        val left = minX * baseCellSize - margin
        val top = minY * baseCellSize - margin
        val right = maxX * baseCellSize + margin
        val bottom = maxY * baseCellSize + margin
        return right >= visibleViewport.left &&
            left <= visibleViewport.right &&
            bottom >= visibleViewport.top &&
            top <= visibleViewport.bottom
    }

    private fun drawArrow(canvas: Canvas, arrow: Arrow, strokeW: Float) {
        if (arrow.points.size < 2) return

        var alpha = 255
        var headX: Float
        var headY: Float
        var headAngleDeg: Float

        val headInsetPx = strokeW * 0.32f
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
            val bodyStopDist = (stopDist - headInsetPx).coerceAtLeast(startDist)

            reusableBodyPath.reset()
            reusablePathMeasure.getSegment(startDist, bodyStopDist, reusableBodyPath, true)
            reusablePathMeasure.getPosTan(stopDist, reusablePos, reusableTan)
            headX = reusablePos[0]
            headY = reusablePos[1]
            headAngleDeg = (atan2(reusableTan[1], reusableTan[0]) * 180.0 / PI).toFloat()
        } else {
            // Fast static path — pull final shaft endpoint slightly inside arrowhead base
            reusableBodyPath.reset()
            val first = arrow.points.first()
            reusableBodyPath.moveTo(first.x * baseCellSize, first.y * baseCellSize)
            val lastIdx = arrow.points.size - 1
            for (i in 1 until lastIdx) {
                val p = arrow.points[i]
                reusableBodyPath.lineTo(p.x * baseCellSize, p.y * baseCellSize)
            }
            val prev = arrow.points[lastIdx - 1]
            val head = arrow.headPoint
            val prevPxX = prev.x * baseCellSize
            val prevPxY = prev.y * baseCellSize
            val headPxX = head.x * baseCellSize
            val headPxY = head.y * baseCellSize
            val dx = headPxX - prevPxX
            val dy = headPxY - prevPxY
            val segLenPx = hypot(dx, dy)
            if (segLenPx > 1e-3f) {
                val inset = min(headInsetPx, segLenPx * 0.45f)
                reusableBodyPath.lineTo(
                    headPxX - (dx / segLenPx) * inset,
                    headPxY - (dy / segLenPx) * inset
                )
            } else {
                reusableBodyPath.lineTo(headPxX, headPxY)
            }

            headX = headPxX
            headY = headPxY
            headAngleDeg = arrow.direction.angleDeg
        }

        val color = arrow.colorInt
        val extrusionColor = darkenColor(color, 0.38f)
        val headSize = strokeW * 2.0f

        // 1. Optional Hint Glow behind the arrow
        if (arrow.isGlowing && alpha > 0) {
            glowPaint.color = Color.argb((hintPulseAlpha * (alpha / 255f)).toInt(), 255, 235, 59)
            canvas.drawPath(reusableBodyPath, glowPaint)
        }

        // 2. Layer 1: 3D Extrusion Base (shifted slightly down-right for tactile 3D depth)
        canvas.save()
        canvas.translate(strokeW * 0.04f, strokeW * 0.16f)
        arrowExtrusionPaint.color = extrusionColor
        arrowExtrusionPaint.alpha = alpha
        arrowHeadExtrusionPaint.color = extrusionColor
        arrowHeadExtrusionPaint.alpha = alpha
        canvas.drawPath(reusableBodyPath, arrowExtrusionPaint)
        drawArrowHead(canvas, headX, headY, headAngleDeg, headSize, arrowHeadExtrusionPaint)
        canvas.restore()

        // 3. Layer 2: Main Crisp Fill
        arrowBodyPaint.color = color
        arrowBodyPaint.alpha = alpha
        arrowHeadPaint.color = color
        arrowHeadPaint.alpha = alpha
        canvas.drawPath(reusableBodyPath, arrowBodyPaint)
        drawArrowHead(canvas, headX, headY, headAngleDeg, headSize, arrowHeadPaint)

        // 4. Red collision flash overlay if colliding
        if (arrow.hitFlashAlpha > 0.01f && alpha > 0) {
            val flashAlpha = (arrow.hitFlashAlpha * 215f * (alpha / 255f)).toInt().coerceIn(0, 255)
            hitFlashBodyPaint.alpha = flashAlpha
            hitFlashHeadPaint.alpha = flashAlpha
            canvas.drawPath(reusableBodyPath, hitFlashBodyPaint)
            drawArrowHead(canvas, headX, headY, headAngleDeg, headSize, hitFlashHeadPaint)
        }

        arrowExtrusionPaint.alpha = 255
        arrowHeadExtrusionPaint.alpha = 255
        arrowBodyPaint.alpha = 255
        arrowHeadPaint.alpha = 255
    }

    private fun drawArrowHead(
        canvas: Canvas,
        x: Float,
        y: Float,
        angleDeg: Float,
        headSize: Float,
        fillPaint: Paint
    ) {
        val halfSize = headSize * 0.5f

        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angleDeg)

        reusableHeadPath.reset()
        reusableHeadPath.moveTo(halfSize * 0.92f, 0f)
        reusableHeadPath.lineTo(-halfSize * 0.52f, -halfSize * 0.80f)
        reusableHeadPath.lineTo(-halfSize * 0.52f, halfSize * 0.80f)
        reusableHeadPath.close()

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

    fun zoomIn() {
        animateZoomTo((scaleFactor * 1.35f).coerceIn(minScale, maxScale))
    }

    fun zoomOut() {
        val next = (scaleFactor / 1.35f).coerceIn(minScale, maxScale)
        animateZoomTo(if (next <= 1.05f) 1.0f else next)
    }

    private fun animateZoomTo(targetScale: Float) {
        if (width <= 0 || height <= 0) return
        val startScale = scaleFactor
        if (abs(targetScale - startScale) < 0.01f) return
        val startTx = translateX
        val startTy = translateY
        val endTx: Float
        val endTy: Float
        if (targetScale <= 1.01f) {
            endTx = (width - boardRect.width()) / 2f
            endTy = (height - boardRect.height()) / 2f
        } else {
            val focusX = width * 0.5f
            val focusY = height * 0.5f
            val actualFactor = targetScale / startScale
            endTx = focusX - (focusX - startTx) * actualFactor
            endTy = focusY - (focusY - startTy) * actualFactor
        }

        cancelCameraAnimation()
        cameraAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220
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
        if (exitSparkleEnabled) {
            spawnExitSparkles(arrow)
        }

        var lastTrailProgress = 0.02f
        val totalArrows = currentLevel?.arrows?.size ?: 12
        val trailStep = when {
            totalArrows <= 30 -> 0.065f
            totalArrows <= 65 -> 0.10f
            else -> 0.14f
        }

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = arrowSpeed.exitDurationMs
            addUpdateListener { anim ->
                if (arrow.state != ArrowState.MOVING) {
                    anim.cancel()
                    return@addUpdateListener
                }
                val progress = anim.animatedValue as Float
                arrow.exitProgress = progress

                if (exitSparkleEnabled && exitEffectTheme.isSuper &&
                    progress in 0.05f..0.72f && (progress - lastTrailProgress) >= trailStep
                ) {
                    lastTrailProgress = progress
                    val bodyLenPx = arrow.totalPathLength() * baseCellSize
                    val extensionLen = max(boardRect.width(), boardRect.height()) * 1.25f + bodyLenPx
                    val slideDist = exitInterpolator.getInterpolation(progress) * extensionLen
                    val headX = arrow.headPoint.x * baseCellSize + arrow.direction.dx * slideDist
                    val headY = arrow.headPoint.y * baseCellSize + arrow.direction.dy * slideDist
                    val margin = baseCellSize * 2f
                    if (headX >= boardRect.left - margin && headX <= boardRect.right + margin &&
                        headY >= boardRect.top - margin && headY <= boardRect.bottom + margin
                    ) {
                        spawnSuperTrailBurst(headX, headY, arrow)
                    }
                }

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
            duration = arrowSpeed.blockedDurationMs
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

    private fun spawnExitSparkles(arrow: Arrow) {
        if (arrow.points.size < 2 || baseCellSize <= 0f) return

        val totalArrows = currentLevel?.arrows?.size ?: 12
        val count = when {
            totalArrows <= 20 -> sparkleRandom.nextInt(18, 25)
            totalArrows <= 46 -> sparkleRandom.nextInt(12, 19)
            totalArrows <= 80 -> sparkleRandom.nextInt(8, 14)
            else -> sparkleRandom.nextInt(6, 11)
        }

        val trailCount = max(1, (count * 0.18f).roundToInt())
        val bodyCount = (count - trailCount).coerceAtLeast(1)

        // Build polyline path for even sampling along the arrow body
        reusableMeasurePath.reset()
        val first = arrow.points.first()
        reusableMeasurePath.moveTo(first.x * baseCellSize, first.y * baseCellSize)
        for (i in 1 until arrow.points.size) {
            val p = arrow.points[i]
            reusableMeasurePath.lineTo(p.x * baseCellSize, p.y * baseCellSize)
        }
        reusablePathMeasure.setPath(reusableMeasurePath, false)
        val pathLen = reusablePathMeasure.length

        val baseColor = arrow.colorInt
        val lightColor = blendWithWhite(baseColor, 0.50f)
        val dirX = arrow.direction.dx.toFloat()
        val dirY = arrow.direction.dy.toFloat()
        val scatterSpread = baseCellSize * 0.34f

        for (i in 0 until bodyCount) {
            val fraction = if (bodyCount == 1) 0.5f else i.toFloat() / (bodyCount - 1)
            val dist = (fraction * pathLen).coerceIn(0f, pathLen)
            reusablePathMeasure.getPosTan(dist, reusablePos, null)

            val jitterX = (sparkleRandom.nextFloat() * 2f - 1f) * scatterSpread
            val jitterY = (sparkleRandom.nextFloat() * 2f - 1f) * scatterSpread
            val staggerDelay = -sparkleRandom.nextFloat() * 120f

            activateSparkleParticle(
                x = reusablePos[0] + jitterX,
                y = reusablePos[1] + jitterY,
                dirX = dirX,
                dirY = dirY,
                ageMs = staggerDelay,
                baseColor = baseColor,
                lightColor = lightColor
            )
        }

        val headX = arrow.headPoint.x * baseCellSize
        val headY = arrow.headPoint.y * baseCellSize
        for (i in 0 until trailCount) {
            val forwardDist = baseCellSize * (0.4f + sparkleRandom.nextFloat() * 1.4f)
            val perpJitter = (sparkleRandom.nextFloat() * 2f - 1f) * scatterSpread * 0.9f
            val px = headX + dirX * forwardDist - dirY * perpJitter
            val py = headY + dirY * forwardDist + dirX * perpJitter
            val staggerDelay = -(35f + sparkleRandom.nextFloat() * 85f)

            activateSparkleParticle(
                x = px,
                y = py,
                dirX = dirX,
                dirY = dirY,
                ageMs = staggerDelay,
                baseColor = baseColor,
                lightColor = lightColor
            )
        }

        if (exitEffectTheme.isSuper) {
            spawnSuperVfx(arrow, exitEffectTheme, pathLen)
        }

        ensureParticleLoopRunning()
    }

    private fun spawnSuperTrailBurst(headX: Float, headY: Float, arrow: Arrow) {
        val theme = exitEffectTheme
        val dirX = arrow.direction.dx.toFloat()
        val dirY = arrow.direction.dy.toFloat()
        val baseColor = arrow.colorInt
        val lightColor = blendWithWhite(baseColor, 0.50f)
        val spread = baseCellSize * 0.25f

        val count = if ((currentLevel?.arrows?.size ?: 12) > 65) 1 else 2
        for (i in 0 until count) {
            val jx = (sparkleRandom.nextFloat() * 2f - 1f) * spread
            val jy = (sparkleRandom.nextFloat() * 2f - 1f) * spread
            activateSparkleParticle(
                x = headX + jx,
                y = headY + jy,
                dirX = -dirX * 0.4f,
                dirY = -dirY * 0.4f,
                ageMs = 0f,
                baseColor = baseColor,
                lightColor = lightColor
            )
        }

        if (theme == ExitEffectTheme.PLASMA_STORM && sparkleRandom.nextFloat() < 0.45f) {
            val ang = sparkleRandom.nextFloat() * (2f * PI.toFloat())
            val len = baseCellSize * (0.55f + sparkleRandom.nextFloat() * 0.65f)
            activateLightningArc(
                x1 = headX,
                y1 = headY,
                x2 = headX + cos(ang) * len,
                y2 = headY + sin(ang) * len,
                ageMs = 0f,
                color = Color.parseColor("#00F5FF"),
                glowColor = Color.parseColor("#A855F7")
            )
        }
        ensureParticleLoopRunning()
    }

    private fun spawnSuperVfx(arrow: Arrow, theme: ExitEffectTheme, pathLen: Float) {
        val midDist = pathLen * 0.5f
        reusablePathMeasure.getPosTan(midDist, reusablePos, null)
        val midX = reusablePos[0]
        val midY = reusablePos[1]
        val headX = arrow.headPoint.x * baseCellSize
        val headY = arrow.headPoint.y * baseCellSize
        val dirX = arrow.direction.dx.toFloat()
        val dirY = arrow.direction.dy.toFloat()

        superOverlayRenderer.triggerExitPulse()
        superOverlayRenderer.spawnBurstOverlay(
            x = (midX + headX) * 0.5f,
            y = (midY + headY) * 0.5f,
            baseCellSize = baseCellSize,
            theme = theme
        )

        when (theme) {
            ExitEffectTheme.PLASMA_STORM -> {
                // Fast electric shockwave pulses
                activateRingEffect(
                    x = headX,
                    y = headY,
                    startRadius = baseCellSize * 0.2f,
                    endRadius = baseCellSize * 1.9f,
                    lifetimeMs = 380f,
                    strokeWidth = (baseCellSize * 0.11f).coerceAtLeast(3f),
                    color = Color.parseColor("#00F5FF"),
                    secondaryColor = Color.parseColor("#A855F7"),
                    isDoubleRing = false
                )
                activateRingEffect(
                    x = midX,
                    y = midY,
                    startRadius = baseCellSize * 0.18f,
                    endRadius = baseCellSize * 1.55f,
                    lifetimeMs = 340f,
                    strokeWidth = (baseCellSize * 0.09f).coerceAtLeast(2.5f),
                    color = Color.parseColor("#A855F7"),
                    secondaryColor = Color.parseColor("#00F5FF"),
                    isDoubleRing = false
                )
                // Jagged lightning arcs along the body & shooting out the head
                val arcCount = if ((currentLevel?.arrows?.size ?: 12) > 60) 4 else 6
                for (i in 0 until arcCount) {
                    val startX: Float
                    val startY: Float
                    val endX: Float
                    val endY: Float
                    if (i < 2) {
                        startX = headX
                        startY = headY
                        val forward = baseCellSize * (1.4f + sparkleRandom.nextFloat() * 1.2f)
                        val spread = (sparkleRandom.nextFloat() * 2f - 1f) * baseCellSize * 0.9f
                        endX = headX + dirX * forward - dirY * spread
                        endY = headY + dirY * forward + dirX * spread
                    } else {
                        val d1 = sparkleRandom.nextFloat() * pathLen
                        reusablePathMeasure.getPosTan(d1, reusablePos, null)
                        startX = reusablePos[0]
                        startY = reusablePos[1]
                        val ang = sparkleRandom.nextFloat() * (2f * PI.toFloat())
                        val len = baseCellSize * (0.9f + sparkleRandom.nextFloat() * 1.2f)
                        endX = startX + cos(ang) * len
                        endY = startY + sin(ang) * len
                    }
                    activateLightningArc(
                        x1 = startX,
                        y1 = startY,
                        x2 = endX,
                        y2 = endY,
                        ageMs = -sparkleRandom.nextFloat() * 90f,
                        color = if (i % 2 == 0) Color.parseColor("#00F5FF") else Color.parseColor("#E879F9"),
                        glowColor = Color.parseColor("#A855F7")
                    )
                }
            }
            ExitEffectTheme.PHOENIX_BLAZE -> {
                activateRingEffect(
                    x = headX,
                    y = headY,
                    startRadius = baseCellSize * 0.25f,
                    endRadius = baseCellSize * 2.2f,
                    lifetimeMs = 440f,
                    strokeWidth = (baseCellSize * 0.13f).coerceAtLeast(3.5f),
                    color = Color.parseColor("#FF6B00"),
                    secondaryColor = Color.parseColor("#FFD60A"),
                    isDoubleRing = true
                )
                activateRingEffect(
                    x = midX,
                    y = midY,
                    startRadius = baseCellSize * 0.2f,
                    endRadius = baseCellSize * 1.7f,
                    lifetimeMs = 400f,
                    strokeWidth = (baseCellSize * 0.10f).coerceAtLeast(3f),
                    color = Color.parseColor("#FF2D00"),
                    secondaryColor = Color.parseColor("#FF9E00"),
                    isDoubleRing = false
                )
            }
            ExitEffectTheme.COSMIC_NOVA -> {
                activateRingEffect(
                    x = midX,
                    y = midY,
                    startRadius = baseCellSize * 0.2f,
                    endRadius = baseCellSize * 2.8f,
                    lifetimeMs = 560f,
                    strokeWidth = (baseCellSize * 0.12f).coerceAtLeast(3.5f),
                    color = Color.parseColor("#A855F7"),
                    secondaryColor = Color.parseColor("#38BDF8"),
                    isDoubleRing = true
                )
                activateRingEffect(
                    x = headX,
                    y = headY,
                    startRadius = baseCellSize * 0.15f,
                    endRadius = baseCellSize * 2.1f,
                    lifetimeMs = 480f,
                    strokeWidth = (baseCellSize * 0.10f).coerceAtLeast(3f),
                    color = Color.parseColor("#F472B6"),
                    secondaryColor = Color.parseColor("#FDE047"),
                    isDoubleRing = false
                )
            }
            ExitEffectTheme.ROYAL_PRISM -> {
                activateRingEffect(
                    x = headX,
                    y = headY,
                    startRadius = baseCellSize * 0.22f,
                    endRadius = baseCellSize * 2.6f,
                    lifetimeMs = 520f,
                    strokeWidth = (baseCellSize * 0.12f).coerceAtLeast(3.5f),
                    color = Color.parseColor("#FFD700"),
                    secondaryColor = Color.parseColor("#00F5FF"),
                    isDoubleRing = true
                )
                activateRingEffect(
                    x = midX,
                    y = midY,
                    startRadius = baseCellSize * 0.18f,
                    endRadius = baseCellSize * 2.0f,
                    lifetimeMs = 480f,
                    strokeWidth = (baseCellSize * 0.10f).coerceAtLeast(3f),
                    color = Color.parseColor("#FF4D8D"),
                    secondaryColor = Color.parseColor("#FFD700"),
                    isDoubleRing = true
                )
            }
            else -> Unit
        }
    }

    private fun activateRingEffect(
        x: Float,
        y: Float,
        startRadius: Float,
        endRadius: Float,
        lifetimeMs: Float,
        strokeWidth: Float,
        color: Int,
        secondaryColor: Int,
        isDoubleRing: Boolean
    ) {
        var slot: RingEffect? = null
        for (i in ringPool.indices) {
            if (!ringPool[i].active) {
                slot = ringPool[i]
                break
            }
        }
        val wasInactive = slot != null
        if (slot == null) {
            slot = ringPool[nextRingOverwriteIndex]
            nextRingOverwriteIndex = (nextRingOverwriteIndex + 1) % ringPool.size
        }

        slot.active = true
        slot.x = x
        slot.y = y
        slot.startRadius = startRadius
        slot.endRadius = endRadius
        slot.ageMs = 0f
        slot.lifetimeMs = lifetimeMs
        slot.strokeWidth = strokeWidth
        slot.color = color
        slot.secondaryColor = secondaryColor
        slot.isDoubleRing = isDoubleRing

        if (wasInactive) {
            activeRingCount++
        }
    }

    private fun activateLightningArc(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        ageMs: Float,
        color: Int,
        glowColor: Int
    ) {
        var slot: LightningArc? = null
        for (i in lightningPool.indices) {
            if (!lightningPool[i].active) {
                slot = lightningPool[i]
                break
            }
        }
        val wasInactive = slot != null
        if (slot == null) {
            slot = lightningPool[nextArcOverwriteIndex]
            nextArcOverwriteIndex = (nextArcOverwriteIndex + 1) % lightningPool.size
        }

        val count = 7
        val dx = x2 - x1
        val dy = y2 - y1
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val perpX = -dy / len
        val perpY = dx / len
        val jagScale = (len * 0.18f).coerceAtLeast(baseCellSize * 0.14f)

        slot.active = true
        slot.pointCount = count
        slot.xs[0] = x1
        slot.ys[0] = y1
        for (i in 1 until count - 1) {
            val t = i.toFloat() / (count - 1)
            val offset = (sparkleRandom.nextFloat() * 2f - 1f) * jagScale
            slot.xs[i] = x1 + dx * t + perpX * offset
            slot.ys[i] = y1 + dy * t + perpY * offset
        }
        slot.xs[count - 1] = x2
        slot.ys[count - 1] = y2

        // Secondary forked branch on ~65% of arcs
        if (sparkleRandom.nextFloat() < 0.65f && count >= 5) {
            slot.hasBranch = true
            val bStartIdx = sparkleRandom.nextInt(1, count - 2)
            slot.branchStartIdx = bStartIdx
            val bx0 = slot.xs[bStartIdx]
            val by0 = slot.ys[bStartIdx]
            val branchAng = atan2(dy, dx) + (if (sparkleRandom.nextBoolean()) 1f else -1f) * (0.45f + sparkleRandom.nextFloat() * 0.45f)
            val branchLen = len * (0.35f + sparkleRandom.nextFloat() * 0.25f)
            val bxEnd = bx0 + cos(branchAng) * branchLen
            val byEnd = by0 + sin(branchAng) * branchLen
            val bPerpX = -(byEnd - by0) / branchLen.coerceAtLeast(1f)
            val bPerpY = (bxEnd - bx0) / branchLen.coerceAtLeast(1f)
            slot.branchXs[0] = bx0
            slot.branchYs[0] = by0
            for (j in 1..2) {
                val bt = j / 3f
                val bOff = (sparkleRandom.nextFloat() * 2f - 1f) * jagScale * 0.65f
                slot.branchXs[j] = bx0 + (bxEnd - bx0) * bt + bPerpX * bOff
                slot.branchYs[j] = by0 + (byEnd - by0) * bt + bPerpY * bOff
            }
            slot.branchXs[3] = bxEnd
            slot.branchYs[3] = byEnd
        } else {
            slot.hasBranch = false
        }

        slot.jitterTimerMs = 0f
        slot.ageMs = ageMs
        slot.lifetimeMs = 240f + sparkleRandom.nextFloat() * 140f
        slot.color = color
        slot.glowColor = glowColor
        slot.strokeWidth = (baseCellSize * 0.09f).coerceAtLeast(2.5f)

        if (wasInactive) {
            activeArcCount++
        }
    }

    private fun activateSparkleParticle(
        x: Float,
        y: Float,
        dirX: Float,
        dirY: Float,
        ageMs: Float,
        baseColor: Int,
        lightColor: Int
    ) {
        var slot: SparkleParticle? = null
        for (i in sparklePool.indices) {
            if (!sparklePool[i].active) {
                slot = sparklePool[i]
                break
            }
        }
        val wasInactive = slot != null
        if (slot == null) {
            slot = sparklePool[nextOverwriteIndex]
            nextOverwriteIndex = (nextOverwriteIndex + 1) % sparklePool.size
        }

        val angle = sparkleRandom.nextFloat() * (2f * PI.toFloat())
        val theme = exitEffectTheme

        val radialSpeed: Float
        val driftSpeed: Float
        val gravityY: Float
        var swirlSpeed = 0f
        val lifetimeMs: Float
        val shapeType: Int
        val sizeFactor: Float
        val chosenColor: Int
        var rotationDeg = sparkleRandom.nextFloat() * 360f
        var rotationSpeedDeg = (sparkleRandom.nextFloat() * 2f - 1f) * 140f

        if (theme == ExitEffectTheme.SPARKLE || theme.useArrowColor) {
            radialSpeed = baseCellSize * (0.55f + sparkleRandom.nextFloat() * 1.15f)
            driftSpeed = baseCellSize * (0.45f + sparkleRandom.nextFloat() * 0.75f)
            gravityY = 0f
            lifetimeMs = 420f + sparkleRandom.nextFloat() * 260f

            val colorRoll = sparkleRandom.nextFloat()
            chosenColor = when {
                colorRoll < 0.55f -> baseColor
                colorRoll < 0.80f -> lightColor
                else -> Color.WHITE
            }
            val isStar = sparkleRandom.nextFloat() < 0.65f
            shapeType = if (isStar) SHAPE_STAR else SHAPE_BOKEH
            sizeFactor = if (isStar) (0.16f + sparkleRandom.nextFloat() * 0.20f) else (0.07f + sparkleRandom.nextFloat() * 0.09f)
        } else {
            val colors = getThemeColors(theme)
            chosenColor = if (colors.isNotEmpty()) colors[sparkleRandom.nextInt(colors.size)] else baseColor

            when (theme) {
                ExitEffectTheme.VALENTINE -> {
                    radialSpeed = baseCellSize * (0.45f + sparkleRandom.nextFloat() * 0.90f)
                    driftSpeed = baseCellSize * (0.25f + sparkleRandom.nextFloat() * 0.50f)
                    gravityY = -1.4f * baseCellSize
                    lifetimeMs = 520f + sparkleRandom.nextFloat() * 280f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = if (roll < 0.75f) SHAPE_HEART else SHAPE_BOKEH
                    sizeFactor = if (shapeType == SHAPE_HEART) (0.18f + sparkleRandom.nextFloat() * 0.16f) else (0.07f + sparkleRandom.nextFloat() * 0.08f)
                    rotationDeg = (sparkleRandom.nextFloat() * 2f - 1f) * 24f
                    rotationSpeedDeg = (sparkleRandom.nextFloat() * 2f - 1f) * 35f
                }
                ExitEffectTheme.CHRISTMAS -> {
                    radialSpeed = baseCellSize * (0.35f + sparkleRandom.nextFloat() * 0.80f)
                    driftSpeed = baseCellSize * (0.20f + sparkleRandom.nextFloat() * 0.45f)
                    gravityY = 1.1f * baseCellSize
                    lifetimeMs = 560f + sparkleRandom.nextFloat() * 300f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = if (roll < 0.70f) SHAPE_SNOWFLAKE else SHAPE_BOKEH
                    sizeFactor = if (shapeType == SHAPE_SNOWFLAKE) (0.18f + sparkleRandom.nextFloat() * 0.16f) else (0.07f + sparkleRandom.nextFloat() * 0.08f)
                    rotationSpeedDeg = (sparkleRandom.nextFloat() * 2f - 1f) * 80f
                }
                ExitEffectTheme.NEW_YEAR -> {
                    radialSpeed = baseCellSize * (1.30f + sparkleRandom.nextFloat() * 1.30f)
                    driftSpeed = baseCellSize * (0.35f + sparkleRandom.nextFloat() * 0.65f)
                    gravityY = 2.2f * baseCellSize
                    lifetimeMs = 460f + sparkleRandom.nextFloat() * 260f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = if (roll < 0.60f) SHAPE_FIREWORK_STREAK else SHAPE_STAR
                    sizeFactor = if (shapeType == SHAPE_FIREWORK_STREAK) (0.20f + sparkleRandom.nextFloat() * 0.16f) else (0.14f + sparkleRandom.nextFloat() * 0.16f)
                }
                ExitEffectTheme.TET -> {
                    radialSpeed = baseCellSize * (0.45f + sparkleRandom.nextFloat() * 0.95f)
                    driftSpeed = baseCellSize * (0.25f + sparkleRandom.nextFloat() * 0.55f)
                    gravityY = 0.85f * baseCellSize
                    lifetimeMs = 520f + sparkleRandom.nextFloat() * 280f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = if (roll < 0.75f) SHAPE_BLOSSOM else SHAPE_STAR
                    sizeFactor = if (shapeType == SHAPE_BLOSSOM) (0.18f + sparkleRandom.nextFloat() * 0.16f) else (0.12f + sparkleRandom.nextFloat() * 0.12f)
                }
                ExitEffectTheme.HALLOWEEN -> {
                    radialSpeed = baseCellSize * (0.60f + sparkleRandom.nextFloat() * 1.05f)
                    driftSpeed = baseCellSize * (0.30f + sparkleRandom.nextFloat() * 0.60f)
                    gravityY = -0.6f * baseCellSize
                    lifetimeMs = 500f + sparkleRandom.nextFloat() * 280f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = if (roll < 0.55f) SHAPE_BAT else SHAPE_STAR
                    sizeFactor = if (shapeType == SHAPE_BAT) (0.20f + sparkleRandom.nextFloat() * 0.16f) else (0.14f + sparkleRandom.nextFloat() * 0.14f)
                    if (shapeType == SHAPE_BAT) {
                        rotationDeg = (sparkleRandom.nextFloat() * 2f - 1f) * 28f
                        rotationSpeedDeg = (sparkleRandom.nextFloat() * 2f - 1f) * 50f
                    }
                }
                ExitEffectTheme.AUTUMN -> {
                    radialSpeed = baseCellSize * (0.45f + sparkleRandom.nextFloat() * 0.90f)
                    driftSpeed = baseCellSize * (0.25f + sparkleRandom.nextFloat() * 0.50f)
                    gravityY = 1.0f * baseCellSize
                    lifetimeMs = 540f + sparkleRandom.nextFloat() * 280f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = when {
                        roll < 0.65f -> SHAPE_MAPLE_LEAF
                        roll < 0.85f -> SHAPE_CRESCENT
                        else -> SHAPE_STAR
                    }
                    sizeFactor = when (shapeType) {
                        SHAPE_MAPLE_LEAF, SHAPE_CRESCENT -> 0.18f + sparkleRandom.nextFloat() * 0.16f
                        else -> 0.13f + sparkleRandom.nextFloat() * 0.12f
                    }
                }
                ExitEffectTheme.SPRING -> {
                    radialSpeed = baseCellSize * (0.45f + sparkleRandom.nextFloat() * 0.90f)
                    driftSpeed = baseCellSize * (0.25f + sparkleRandom.nextFloat() * 0.50f)
                    gravityY = -0.35f * baseCellSize
                    lifetimeMs = 500f + sparkleRandom.nextFloat() * 260f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = if (roll < 0.75f) SHAPE_CLOVER else SHAPE_BOKEH
                    sizeFactor = if (shapeType == SHAPE_CLOVER) (0.18f + sparkleRandom.nextFloat() * 0.16f) else (0.07f + sparkleRandom.nextFloat() * 0.08f)
                }
                ExitEffectTheme.PLASMA_STORM -> {
                    radialSpeed = baseCellSize * (1.25f + sparkleRandom.nextFloat() * 1.45f)
                    driftSpeed = baseCellSize * (0.40f + sparkleRandom.nextFloat() * 0.70f)
                    gravityY = 0f
                    lifetimeMs = 420f + sparkleRandom.nextFloat() * 220f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = when {
                        roll < 0.50f -> SHAPE_LIGHTNING_SPARK
                        roll < 0.80f -> SHAPE_FIREWORK_STREAK
                        else -> SHAPE_STAR
                    }
                    sizeFactor = when (shapeType) {
                        SHAPE_LIGHTNING_SPARK -> 0.22f + sparkleRandom.nextFloat() * 0.18f
                        SHAPE_FIREWORK_STREAK -> 0.20f + sparkleRandom.nextFloat() * 0.15f
                        else -> 0.16f + sparkleRandom.nextFloat() * 0.14f
                    }
                }
                ExitEffectTheme.PHOENIX_BLAZE -> {
                    radialSpeed = baseCellSize * (0.65f + sparkleRandom.nextFloat() * 1.10f)
                    driftSpeed = baseCellSize * (0.25f + sparkleRandom.nextFloat() * 0.55f)
                    gravityY = -2.6f * baseCellSize
                    swirlSpeed = (sparkleRandom.nextFloat() * 2f - 1f) * 1.8f
                    lifetimeMs = 500f + sparkleRandom.nextFloat() * 280f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = when {
                        roll < 0.50f -> SHAPE_FLAME
                        roll < 0.72f -> SHAPE_FEATHER
                        roll < 0.88f -> SHAPE_FIREWORK_STREAK
                        else -> SHAPE_BOKEH
                    }
                    sizeFactor = when (shapeType) {
                        SHAPE_FLAME -> 0.22f + sparkleRandom.nextFloat() * 0.18f
                        SHAPE_FEATHER -> 0.24f + sparkleRandom.nextFloat() * 0.16f
                        SHAPE_FIREWORK_STREAK -> 0.18f + sparkleRandom.nextFloat() * 0.14f
                        else -> 0.08f + sparkleRandom.nextFloat() * 0.08f
                    }
                    if (shapeType == SHAPE_FLAME) {
                        rotationDeg = (sparkleRandom.nextFloat() * 2f - 1f) * 18f
                        rotationSpeedDeg = (sparkleRandom.nextFloat() * 2f - 1f) * 30f
                    }
                }
                ExitEffectTheme.COSMIC_NOVA -> {
                    radialSpeed = baseCellSize * (0.85f + sparkleRandom.nextFloat() * 1.25f)
                    driftSpeed = baseCellSize * (0.25f + sparkleRandom.nextFloat() * 0.45f)
                    gravityY = 0f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = when {
                        roll < 0.38f -> SHAPE_STAR_8
                        roll < 0.62f -> SHAPE_METEOR
                        roll < 0.80f -> SHAPE_STAR
                        else -> SHAPE_BOKEH
                    }
                    swirlSpeed = if (shapeType == SHAPE_METEOR) {
                        0f
                    } else {
                        (if (sparkleRandom.nextBoolean()) 1f else -1f) * (2.4f + sparkleRandom.nextFloat() * 1.8f)
                    }
                    lifetimeMs = if (shapeType == SHAPE_METEOR) (460f + sparkleRandom.nextFloat() * 200f) else (580f + sparkleRandom.nextFloat() * 300f)
                    sizeFactor = when (shapeType) {
                        SHAPE_STAR_8 -> 0.24f + sparkleRandom.nextFloat() * 0.18f
                        SHAPE_METEOR -> 0.20f + sparkleRandom.nextFloat() * 0.14f
                        SHAPE_STAR -> 0.17f + sparkleRandom.nextFloat() * 0.14f
                        else -> 0.09f + sparkleRandom.nextFloat() * 0.09f
                    }
                }
                ExitEffectTheme.ROYAL_PRISM -> {
                    radialSpeed = baseCellSize * (0.80f + sparkleRandom.nextFloat() * 1.20f)
                    driftSpeed = baseCellSize * (0.30f + sparkleRandom.nextFloat() * 0.55f)
                    gravityY = -0.50f * baseCellSize
                    lifetimeMs = 560f + sparkleRandom.nextFloat() * 280f
                    val roll = sparkleRandom.nextFloat()
                    shapeType = when {
                        roll < 0.45f -> SHAPE_DIAMOND
                        roll < 0.80f -> SHAPE_STAR_8
                        else -> SHAPE_BOKEH
                    }
                    sizeFactor = when (shapeType) {
                        SHAPE_DIAMOND -> 0.22f + sparkleRandom.nextFloat() * 0.18f
                        SHAPE_STAR_8 -> 0.20f + sparkleRandom.nextFloat() * 0.16f
                        else -> 0.08f + sparkleRandom.nextFloat() * 0.09f
                    }
                }
                else -> {
                    radialSpeed = baseCellSize * (0.55f + sparkleRandom.nextFloat() * 1.15f)
                    driftSpeed = baseCellSize * (0.45f + sparkleRandom.nextFloat() * 0.75f)
                    gravityY = 0f
                    lifetimeMs = 450f + sparkleRandom.nextFloat() * 240f
                    shapeType = SHAPE_STAR
                    sizeFactor = 0.16f + sparkleRandom.nextFloat() * 0.18f
                }
            }
        }

        slot.active = true
        slot.x = x
        slot.y = y
        slot.vx = cos(angle) * radialSpeed + dirX * driftSpeed
        slot.vy = sin(angle) * radialSpeed + dirY * driftSpeed
        slot.gravityY = gravityY
        slot.swirlSpeed = swirlSpeed
        slot.ageMs = ageMs
        slot.lifetimeMs = lifetimeMs
        slot.baseSize = (baseCellSize * sizeFactor).coerceAtLeast(3.5f)
        slot.rotationDeg = rotationDeg
        slot.rotationSpeedDeg = rotationSpeedDeg
        slot.color = chosenColor
        slot.shapeType = shapeType

        if (wasInactive) {
            activeSparkleCount++
        }
    }

    private fun ensureParticleLoopRunning() {
        if (particleAnimator != null || (activeSparkleCount <= 0 && activeRingCount <= 0 && activeArcCount <= 0 && !superOverlayRenderer.hasActiveOverlays() && !isAmbientActive())) return
        lastParticleFrameNanos = System.nanoTime()
        particleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                val now = System.nanoTime()
                val dtSec = ((now - lastParticleFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastParticleFrameNanos = now
                updateSparkleParticles(dtSec)
                invalidate()
                if (activeSparkleCount <= 0 && activeRingCount <= 0 && activeArcCount <= 0 && !superOverlayRenderer.hasActiveOverlays() && !isAmbientActive()) {
                    cancel()
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (particleAnimator === animation) particleAnimator = null
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (particleAnimator === animation) particleAnimator = null
                }
            })
            start()
        }
    }

    private fun updateSparkleParticles(dtSec: Float) {
        val dtMs = dtSec * 1000f
        val drag = 0.94f.pow(dtSec * 60f)

        superOverlayRenderer.update(dtSec, isAmbientActive(), exitEffectTheme)

        if (activeSparkleCount > 0) {
            for (p in sparklePool) {
                if (!p.active) continue
                p.ageMs += dtMs
                if (p.ageMs < 0f) continue
                if (p.ageMs >= p.lifetimeMs) {
                    p.active = false
                    activeSparkleCount = (activeSparkleCount - 1).coerceAtLeast(0)
                    continue
                }
                if (p.swirlSpeed != 0f) {
                    val rot = p.swirlSpeed * dtSec
                    val c = cos(rot)
                    val s = sin(rot)
                    val nvx = p.vx * c - p.vy * s
                    val nvy = p.vx * s + p.vy * c
                    p.vx = nvx
                    p.vy = nvy
                }
                p.vy += p.gravityY * dtSec
                p.x += p.vx * dtSec
                p.y += p.vy * dtSec
                p.vx *= drag
                p.vy *= drag
                p.rotationDeg += p.rotationSpeedDeg * dtSec
            }
        }

        if (activeRingCount > 0) {
            for (ring in ringPool) {
                if (!ring.active) continue
                ring.ageMs += dtMs
                if (ring.ageMs >= ring.lifetimeMs) {
                    ring.active = false
                    activeRingCount = (activeRingCount - 1).coerceAtLeast(0)
                }
            }
        }

        if (activeArcCount > 0) {
            val jitterAmp = baseCellSize * 0.09f
            for (arc in lightningPool) {
                if (!arc.active) continue
                arc.ageMs += dtMs
                if (arc.ageMs >= arc.lifetimeMs) {
                    arc.active = false
                    activeArcCount = (activeArcCount - 1).coerceAtLeast(0)
                    continue
                }
                if (arc.ageMs >= 0f) {
                    arc.jitterTimerMs += dtMs
                    if (arc.jitterTimerMs >= 45f) {
                        arc.jitterTimerMs = 0f
                        for (i in 1 until arc.pointCount - 1) {
                            arc.xs[i] += (sparkleRandom.nextFloat() * 2f - 1f) * jitterAmp
                            arc.ys[i] += (sparkleRandom.nextFloat() * 2f - 1f) * jitterAmp
                        }
                        if (arc.hasBranch) {
                            arc.branchXs[0] = arc.xs[arc.branchStartIdx]
                            arc.branchYs[0] = arc.ys[arc.branchStartIdx]
                            for (j in 1..2) {
                                arc.branchXs[j] += (sparkleRandom.nextFloat() * 2f - 1f) * jitterAmp * 0.7f
                                arc.branchYs[j] += (sparkleRandom.nextFloat() * 2f - 1f) * jitterAmp * 0.7f
                            }
                        }
                    }
                }
            }
        }
    }

    private fun drawRingEffects(canvas: Canvas) {
        for (ring in ringPool) {
            if (!ring.active || ring.ageMs < 0f) continue
            val p = (ring.ageMs / ring.lifetimeMs).coerceIn(0f, 1f)
            val eased = 1f - (1f - p).pow(3f)
            val radius = ring.startRadius + (ring.endRadius - ring.startRadius) * eased
            val alpha = ((1f - p).pow(1.3f) * 235f).toInt().coerceIn(0, 255)
            if (alpha <= 0) continue

            // Wide soft glow ring
            sparkleStrokePaint.color = ring.color
            sparkleStrokePaint.alpha = (alpha * 0.28f).toInt().coerceIn(0, 255)
            sparkleStrokePaint.strokeWidth = ring.strokeWidth * 2.4f * (1f - p * 0.4f)
            canvas.drawCircle(ring.x, ring.y, radius, sparkleStrokePaint)

            // Crisp main shockwave ring
            sparkleStrokePaint.alpha = alpha
            sparkleStrokePaint.strokeWidth = ring.strokeWidth * (1f - p * 0.55f)
            canvas.drawCircle(ring.x, ring.y, radius, sparkleStrokePaint)

            // Optional inner secondary ring
            if (ring.isDoubleRing && p > 0.10f) {
                val p2 = ((p - 0.10f) / 0.90f).coerceIn(0f, 1f)
                val eased2 = 1f - (1f - p2).pow(2.5f)
                val radius2 = ring.startRadius + (ring.endRadius * 0.78f - ring.startRadius) * eased2
                val alpha2 = ((1f - p2).pow(1.4f) * 200f).toInt().coerceIn(0, 255)
                if (alpha2 > 0) {
                    sparkleStrokePaint.color = ring.secondaryColor
                    sparkleStrokePaint.alpha = alpha2
                    sparkleStrokePaint.strokeWidth = ring.strokeWidth * 0.75f * (1f - p2 * 0.5f)
                    canvas.drawCircle(ring.x, ring.y, radius2, sparkleStrokePaint)
                }
            }
        }
        sparkleStrokePaint.alpha = 255
    }

    private fun drawLightningArcs(canvas: Canvas) {
        for (arc in lightningPool) {
            if (!arc.active || arc.ageMs < 0f || arc.pointCount < 2) continue
            val p = (arc.ageMs / arc.lifetimeMs).coerceIn(0f, 1f)
            val flicker = if (((arc.ageMs / 35f).toInt() % 2) == 0) 1f else 0.72f
            val alpha = ((1f - p).pow(1.2f) * flicker * 255f).toInt().coerceIn(0, 255)
            if (alpha <= 0) continue

            reusableStarPath.reset()
            reusableStarPath.moveTo(arc.xs[0], arc.ys[0])
            for (i in 1 until arc.pointCount) {
                reusableStarPath.lineTo(arc.xs[i], arc.ys[i])
            }
            if (arc.hasBranch) {
                reusableStarPath.moveTo(arc.branchXs[0], arc.branchYs[0])
                for (j in 1..3) {
                    reusableStarPath.lineTo(arc.branchXs[j], arc.branchYs[j])
                }
            }

            // Outer plasma glow
            sparkleStrokePaint.color = arc.glowColor
            sparkleStrokePaint.alpha = (alpha * 0.30f).toInt().coerceIn(0, 255)
            sparkleStrokePaint.strokeWidth = arc.strokeWidth * 3.0f
            canvas.drawPath(reusableStarPath, sparkleStrokePaint)

            // Main electric color
            sparkleStrokePaint.color = arc.color
            sparkleStrokePaint.alpha = alpha
            sparkleStrokePaint.strokeWidth = arc.strokeWidth * 1.25f
            canvas.drawPath(reusableStarPath, sparkleStrokePaint)

            // Razor-sharp white core
            sparkleStrokePaint.color = Color.WHITE
            sparkleStrokePaint.alpha = alpha
            sparkleStrokePaint.strokeWidth = (arc.strokeWidth * 0.45f).coerceAtLeast(1.2f)
            canvas.drawPath(reusableStarPath, sparkleStrokePaint)
        }
        sparkleStrokePaint.alpha = 255
    }

    private fun drawSparkleParticles(canvas: Canvas) {
        for (p in sparklePool) {
            if (!p.active || p.ageMs < 0f) continue
            val progress = (p.ageMs / p.lifetimeMs).coerceIn(0f, 1f)

            // Pop-in over first 18%, then smooth shrink
            val scale = if (progress < 0.18f) {
                progress / 0.18f
            } else {
                1f - (progress - 0.18f) / 0.82f
            }.coerceIn(0f, 1f)

            val alphaRatio = (1f - progress).pow(1.4f).coerceIn(0f, 1f)
            val mainAlpha = (alphaRatio * 255f).toInt().coerceIn(0, 255)
            if (mainAlpha <= 0 || scale <= 0.01f) continue

            val radius = p.baseSize * scale

            when (p.shapeType) {
                SHAPE_BOKEH -> {
                    sparkleFillPaint.color = p.color
                    sparkleFillPaint.alpha = (mainAlpha * 0.30f).toInt().coerceIn(0, 255)
                    canvas.drawCircle(p.x, p.y, radius * 1.6f, sparkleFillPaint)

                    sparkleFillPaint.alpha = mainAlpha
                    canvas.drawCircle(p.x, p.y, radius, sparkleFillPaint)
                }
                SHAPE_SNOWFLAKE -> {
                    canvas.save()
                    canvas.translate(p.x, p.y)
                    canvas.rotate(p.rotationDeg)
                    drawSnowflake(canvas, radius, p.color, mainAlpha)
                    canvas.restore()
                }
                SHAPE_FIREWORK_STREAK -> {
                    val streakAngle = (atan2(p.vy, p.vx) * 180.0 / PI).toFloat()
                    canvas.save()
                    canvas.translate(p.x, p.y)
                    canvas.rotate(streakAngle)
                    drawFireworkStreak(canvas, radius, p.color, mainAlpha)
                    canvas.restore()
                }
                SHAPE_METEOR -> {
                    val meteorAngle = (atan2(p.vy, p.vx) * 180.0 / PI).toFloat()
                    canvas.save()
                    canvas.translate(p.x, p.y)
                    canvas.rotate(meteorAngle)
                    drawMeteor(canvas, radius, p.color, mainAlpha)
                    canvas.restore()
                }
                else -> {
                    canvas.save()
                    canvas.translate(p.x, p.y)
                    canvas.rotate(p.rotationDeg)

                    // Soft outer glow (30% alpha, 1.3x scale)
                    sparkleFillPaint.color = p.color
                    sparkleFillPaint.alpha = (mainAlpha * 0.30f).toInt().coerceIn(0, 255)
                    buildShapePath(p.shapeType, radius * 1.30f)
                    canvas.drawPath(reusableStarPath, sparkleFillPaint)

                    // Main colored shape
                    sparkleFillPaint.alpha = mainAlpha
                    buildShapePath(p.shapeType, radius)
                    canvas.drawPath(reusableStarPath, sparkleFillPaint)

                    // Extra inner details per hero shape
                    when (p.shapeType) {
                        SHAPE_FLAME -> {
                            // 3-layer blazing flame core (warm yellow -> white)
                            sparkleFillPaint.color = Color.parseColor("#FFF3B0")
                            sparkleFillPaint.alpha = mainAlpha
                            buildShapePath(SHAPE_FLAME, radius * 0.58f)
                            canvas.drawPath(reusableStarPath, sparkleFillPaint)

                            sparkleCorePaint.alpha = mainAlpha
                            buildShapePath(SHAPE_FLAME, radius * 0.32f)
                            canvas.drawPath(reusableStarPath, sparkleCorePaint)
                        }
                        SHAPE_DIAMOND -> {
                            // Faceted prism specular cross-lines + bright center
                            sparkleStrokePaint.color = Color.WHITE
                            sparkleStrokePaint.alpha = (mainAlpha * 0.85f).toInt().coerceIn(0, 255)
                            sparkleStrokePaint.strokeWidth = (radius * 0.14f).coerceAtLeast(1.2f)
                            canvas.drawLine(0f, -radius * 0.95f, 0f, radius * 0.95f, sparkleStrokePaint)
                            canvas.drawLine(-radius * 0.65f, 0f, radius * 0.65f, 0f, sparkleStrokePaint)
                        }
                        SHAPE_FEATHER -> {
                            // Bright feather shaft highlight
                            sparkleStrokePaint.color = Color.parseColor("#FFF3B0")
                            sparkleStrokePaint.alpha = mainAlpha
                            sparkleStrokePaint.strokeWidth = (radius * 0.14f).coerceAtLeast(1.2f)
                            canvas.drawLine(0f, -radius * 1.0f, 0f, radius * 0.95f, sparkleStrokePaint)
                        }
                        SHAPE_STAR, SHAPE_BLOSSOM, SHAPE_STAR_8 -> {
                            sparkleCorePaint.alpha = mainAlpha
                            buildShapePath(p.shapeType, radius * 0.44f)
                            canvas.drawPath(reusableStarPath, sparkleCorePaint)
                        }
                    }

                    canvas.restore()
                }
            }
        }
        sparkleFillPaint.alpha = 255
        sparkleCorePaint.alpha = 255
        sparkleStrokePaint.alpha = 255
    }

    private fun buildShapePath(shapeType: Int, radius: Float) {
        when (shapeType) {
            SHAPE_HEART -> buildHeartPath(radius)
            SHAPE_BLOSSOM -> buildBlossomPath(radius)
            SHAPE_BAT -> buildBatPath(radius)
            SHAPE_MAPLE_LEAF -> buildMapleLeafPath(radius)
            SHAPE_CLOVER -> buildCloverPath(radius)
            SHAPE_CRESCENT -> buildCrescentPath(radius)
            SHAPE_LIGHTNING_SPARK -> buildLightningSparkPath(radius)
            SHAPE_FLAME -> buildFlamePath(radius)
            SHAPE_STAR_8 -> buildEightPointStarPath(radius)
            SHAPE_DIAMOND -> buildDiamondPath(radius)
            SHAPE_FEATHER -> buildFeatherPath(radius)
            else -> buildFourPointStarPath(radius)
        }
    }

    private fun buildFeatherPath(r: Float) {
        reusableStarPath.reset()
        reusableStarPath.moveTo(0f, -r * 1.25f)
        reusableStarPath.cubicTo(r * 0.68f, -r * 0.55f, r * 0.58f, r * 0.55f, 0f, r * 1.10f)
        reusableStarPath.cubicTo(-r * 0.58f, r * 0.55f, -r * 0.68f, -r * 0.55f, 0f, -r * 1.25f)
        reusableStarPath.close()
    }

    private fun drawMeteor(canvas: Canvas, r: Float, color: Int, alpha: Int) {
        val tailLen = r * 2.4f
        sparkleStrokePaint.color = color
        sparkleStrokePaint.alpha = (alpha * 0.35f).toInt().coerceIn(0, 255)
        sparkleStrokePaint.strokeWidth = (r * 0.62f).coerceAtLeast(2.2f)
        canvas.drawLine(-tailLen, 0f, r * 0.35f, 0f, sparkleStrokePaint)

        sparkleStrokePaint.alpha = alpha
        sparkleStrokePaint.strokeWidth = (r * 0.30f).coerceAtLeast(1.4f)
        canvas.drawLine(-tailLen * 0.72f, 0f, r * 0.40f, 0f, sparkleStrokePaint)

        sparkleCorePaint.alpha = alpha
        buildFourPointStarPath(r * 0.65f)
        canvas.save()
        canvas.translate(r * 0.42f, 0f)
        canvas.drawPath(reusableStarPath, sparkleCorePaint)
        canvas.restore()
    }

    private fun buildLightningSparkPath(r: Float) {
        reusableStarPath.reset()
        reusableStarPath.moveTo(r * 0.25f, -r)
        reusableStarPath.lineTo(-r * 0.45f, -r * 0.05f)
        reusableStarPath.lineTo(r * 0.05f, -r * 0.05f)
        reusableStarPath.lineTo(-r * 0.25f, r)
        reusableStarPath.lineTo(r * 0.45f, r * 0.05f)
        reusableStarPath.lineTo(-r * 0.05f, r * 0.05f)
        reusableStarPath.close()
    }

    private fun buildFlamePath(r: Float) {
        reusableStarPath.reset()
        reusableStarPath.moveTo(0f, -r * 1.15f)
        reusableStarPath.cubicTo(r * 0.85f, -r * 0.20f, r * 0.80f, r * 0.80f, 0f, r * 0.90f)
        reusableStarPath.cubicTo(-r * 0.80f, r * 0.80f, -r * 0.85f, -r * 0.20f, 0f, -r * 1.15f)
        reusableStarPath.close()
    }

    private fun buildEightPointStarPath(r: Float) {
        val inner = r * 0.28f
        val mid = r * 0.68f
        reusableStarPath.reset()
        for (i in 0 until 16) {
            val angle = (i * 22.5 - 90.0) * PI / 180.0
            val rad = when {
                i % 4 == 0 -> r
                i % 2 == 0 -> mid
                else -> inner
            }
            val px = (cos(angle) * rad).toFloat()
            val py = (sin(angle) * rad).toFloat()
            if (i == 0) reusableStarPath.moveTo(px, py) else reusableStarPath.lineTo(px, py)
        }
        reusableStarPath.close()
    }

    private fun buildDiamondPath(r: Float) {
        reusableStarPath.reset()
        reusableStarPath.moveTo(0f, -r * 1.15f)
        reusableStarPath.lineTo(r * 0.78f, 0f)
        reusableStarPath.lineTo(0f, r * 1.15f)
        reusableStarPath.lineTo(-r * 0.78f, 0f)
        reusableStarPath.close()
    }

    private fun buildFourPointStarPath(outerRadius: Float) {
        val innerRadius = outerRadius * 0.26f
        val diag = innerRadius * 0.70710677f
        reusableStarPath.reset()
        reusableStarPath.moveTo(0f, -outerRadius)
        reusableStarPath.lineTo(diag, -diag)
        reusableStarPath.lineTo(outerRadius, 0f)
        reusableStarPath.lineTo(diag, diag)
        reusableStarPath.lineTo(0f, outerRadius)
        reusableStarPath.lineTo(-diag, diag)
        reusableStarPath.lineTo(-outerRadius, 0f)
        reusableStarPath.lineTo(-diag, -diag)
        reusableStarPath.close()
    }

    private fun buildHeartPath(r: Float) {
        reusableStarPath.reset()
        reusableStarPath.moveTo(0f, r * 0.85f)
        reusableStarPath.cubicTo(-r * 1.15f, r * 0.15f, -r * 0.95f, -r * 0.95f, 0f, -r * 0.35f)
        reusableStarPath.cubicTo(r * 0.95f, -r * 0.95f, r * 1.15f, r * 0.15f, 0f, r * 0.85f)
        reusableStarPath.close()
    }

    private fun buildBlossomPath(r: Float) {
        reusableStarPath.reset()
        val inner = r * 0.28f
        for (i in 0 until 5) {
            val baseAngle = (i * 72.0 - 90.0) * PI / 180.0
            val leftAngle = baseAngle - 0.52
            val rightAngle = baseAngle + 0.52
            val tipX = (cos(baseAngle) * r).toFloat()
            val tipY = (sin(baseAngle) * r).toFloat()
            val cp1X = (cos(leftAngle) * r * 0.95f).toFloat()
            val cp1Y = (sin(leftAngle) * r * 0.95f).toFloat()
            val cp2X = (cos(rightAngle) * r * 0.95f).toFloat()
            val cp2Y = (sin(rightAngle) * r * 0.95f).toFloat()
            val nextStartAngle = baseAngle + 0.6283185
            val endX = (cos(nextStartAngle) * inner).toFloat()
            val endY = (sin(nextStartAngle) * inner).toFloat()

            if (i == 0) {
                val prevStartAngle = baseAngle - 0.6283185
                reusableStarPath.moveTo((cos(prevStartAngle) * inner).toFloat(), (sin(prevStartAngle) * inner).toFloat())
            }
            reusableStarPath.quadTo(cp1X, cp1Y, tipX, tipY)
            reusableStarPath.quadTo(cp2X, cp2Y, endX, endY)
        }
        reusableStarPath.close()
    }

    private fun buildBatPath(r: Float) {
        reusableStarPath.reset()
        reusableStarPath.moveTo(0f, -r * 0.35f)
        // Left ear & wing
        reusableStarPath.lineTo(-r * 0.18f, -r * 0.58f)
        reusableStarPath.lineTo(-r * 0.25f, -r * 0.25f)
        reusableStarPath.quadTo(-r * 0.72f, -r * 0.72f, -r * 1.15f, -r * 0.15f)
        reusableStarPath.quadTo(-r * 0.78f, r * 0.05f, -r * 0.62f, r * 0.32f)
        reusableStarPath.quadTo(-r * 0.38f, r * 0.12f, -r * 0.22f, r * 0.38f)
        // Tail
        reusableStarPath.lineTo(0f, r * 0.55f)
        // Right wing & ear
        reusableStarPath.lineTo(r * 0.22f, r * 0.38f)
        reusableStarPath.quadTo(r * 0.38f, r * 0.12f, r * 0.62f, r * 0.32f)
        reusableStarPath.quadTo(r * 0.78f, r * 0.05f, r * 1.15f, -r * 0.15f)
        reusableStarPath.quadTo(r * 0.72f, -r * 0.72f, r * 0.25f, -r * 0.25f)
        reusableStarPath.lineTo(r * 0.18f, -r * 0.58f)
        reusableStarPath.close()
    }

    private fun buildMapleLeafPath(r: Float) {
        reusableStarPath.reset()
        reusableStarPath.moveTo(0f, -r)
        reusableStarPath.lineTo(r * 0.22f, -r * 0.45f)
        reusableStarPath.lineTo(r * 0.72f, -r * 0.58f)
        reusableStarPath.lineTo(r * 0.46f, -r * 0.12f)
        reusableStarPath.lineTo(r * 0.92f, r * 0.08f)
        reusableStarPath.lineTo(r * 0.36f, r * 0.32f)
        reusableStarPath.lineTo(r * 0.42f, r * 0.62f)
        reusableStarPath.lineTo(r * 0.07f, r * 0.52f)
        reusableStarPath.lineTo(0f, r * 0.95f)
        reusableStarPath.lineTo(-r * 0.07f, r * 0.52f)
        reusableStarPath.lineTo(-r * 0.42f, r * 0.62f)
        reusableStarPath.lineTo(-r * 0.36f, r * 0.32f)
        reusableStarPath.lineTo(-r * 0.92f, r * 0.08f)
        reusableStarPath.lineTo(-r * 0.46f, -r * 0.12f)
        reusableStarPath.lineTo(-r * 0.72f, -r * 0.58f)
        reusableStarPath.lineTo(-r * 0.22f, -r * 0.45f)
        reusableStarPath.close()
    }

    private fun buildCloverPath(r: Float) {
        reusableStarPath.reset()
        val lobeOffset = r * 0.44f
        val lobeRadius = r * 0.46f
        reusableStarPath.addCircle(0f, -lobeOffset, lobeRadius, Path.Direction.CW)
        reusableStarPath.addCircle(lobeOffset, 0f, lobeRadius, Path.Direction.CW)
        reusableStarPath.addCircle(0f, lobeOffset, lobeRadius, Path.Direction.CW)
        reusableStarPath.addCircle(-lobeOffset, 0f, lobeRadius, Path.Direction.CW)
    }

    private fun buildCrescentPath(r: Float) {
        reusableStarPath.reset()
        reusableStarPath.moveTo(0f, -r)
        reusableStarPath.cubicTo(r * 0.85f, -r * 0.80f, r * 0.85f, r * 0.80f, 0f, r)
        reusableStarPath.cubicTo(r * 0.32f, r * 0.55f, r * 0.32f, -r * 0.55f, 0f, -r)
        reusableStarPath.close()
    }

    private fun drawSnowflake(canvas: Canvas, r: Float, color: Int, alpha: Int) {
        sparkleStrokePaint.color = color
        sparkleStrokePaint.alpha = alpha
        sparkleStrokePaint.strokeWidth = (r * 0.18f).coerceAtLeast(1.4f)

        for (i in 0 until 3) {
            val angle = i * PI / 3.0
            val dx = (cos(angle) * r).toFloat()
            val dy = (sin(angle) * r).toFloat()
            canvas.drawLine(-dx, -dy, dx, dy, sparkleStrokePaint)
        }
        sparkleCorePaint.alpha = alpha
        canvas.drawCircle(0f, 0f, r * 0.22f, sparkleCorePaint)
    }

    private fun drawFireworkStreak(canvas: Canvas, r: Float, color: Int, alpha: Int) {
        val len = r * 1.9f
        sparkleStrokePaint.color = color
        sparkleStrokePaint.alpha = (alpha * 0.45f).toInt().coerceIn(0, 255)
        sparkleStrokePaint.strokeWidth = (r * 0.55f).coerceAtLeast(2.0f)
        canvas.drawLine(-len, 0f, r * 0.4f, 0f, sparkleStrokePaint)

        sparkleStrokePaint.alpha = alpha
        sparkleStrokePaint.strokeWidth = (r * 0.28f).coerceAtLeast(1.4f)
        canvas.drawLine(-len * 0.75f, 0f, r * 0.45f, 0f, sparkleStrokePaint)

        sparkleCorePaint.alpha = alpha
        canvas.drawCircle(r * 0.45f, 0f, (r * 0.26f).coerceAtLeast(1.5f), sparkleCorePaint)
    }

    private fun blendWithWhite(color: Int, whiteRatio: Float): Int {
        val inv = 1f - whiteRatio
        val r = (Color.red(color) * inv + 255f * whiteRatio).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * inv + 255f * whiteRatio).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * inv + 255f * whiteRatio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val keep = (1f - factor).coerceIn(0f, 1f)
        val r = (Color.red(color) * keep).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * keep).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * keep).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun clearSparkles() {
        particleAnimator?.cancel()
        particleAnimator = null
        for (p in sparklePool) {
            p.active = false
        }
        activeSparkleCount = 0
        nextOverwriteIndex = 0
        for (ring in ringPool) {
            ring.active = false
        }
        activeRingCount = 0
        nextRingOverwriteIndex = 0
        for (arc in lightningPool) {
            arc.active = false
        }
        activeArcCount = 0
        nextArcOverwriteIndex = 0
        superOverlayRenderer.clear()
    }

    private fun cancelCameraAnimation() {
        cameraAnimator?.cancel()
        cameraAnimator = null
    }

    private fun cancelAllAnimations() {
        cancelCameraAnimation()
        clearSparkles()
        hintPulseAnimator?.cancel()
        hintPulseAnimator = null
        activeAnimators.toList().forEach { it.cancel() }
        activeAnimators.clear()
        perArrowAnimators.clear()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isViewAttached = true
        if (isAmbientActive()) {
            ensureParticleLoopRunning()
        }
    }

    override fun onDetachedFromWindow() {
        isViewAttached = false
        cancelAllAnimations()
        super.onDetachedFromWindow()
    }
}
