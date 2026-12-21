package com.phamthang.base.ui.default_ui.setup

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.BidiFormatter
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.animation.PathInterpolator
import androidx.core.content.res.ResourcesCompat
import com.phamthang.base.R
import kotlin.math.max
import kotlin.math.min

/**
 * Chữ "Hello" tự viết theo nét như màn chào của iOS.
 *
 * Dùng font `res/font/macintosh_skeletal_hello.otf` (cắt từ Macintosh Skeletal Variable, độ dày Regular).
 * Trong font này mỗi nét bút là một đường bao hình ống riêng, bắt đầu ở đầu nét và xếp theo thứ tự viết.
 * Để "viết", mỗi ống được tô dần từ đầu nét: lấy hai cạnh ống đi từ điểm đầu, cùng dài theo tiến độ,
 * rồi khép lại. Các nét lần lượt hiện ra với tốc độ bút đều.
 *
 * CHỈ DÙNG CHO BẢN DEMO: nét chữ là của Apple, giấy phép chỉ cho phi thương mại.
 * Phải thay font trước khi phát hành (xem tools/hello_font/make_hello_font.py).
 *
 * Chữ không có trong font (vd. tiếng Amharic ሰላም) dùng font hệ thống: bút chạy theo viền chữ rồi tô đầy.
 *
 * Đọc `android:text` và `android:textSize` từ XML. Gọi [play] để bắt đầu viết.
 */
class HelloStrokeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private enum class Mode {
        /** Font chữ viết tay: tô dần từng ống nét bút. */
        HANDWRITING,

        /** Font hệ thống: bút chạy theo viền chữ rồi tô đầy. */
        OUTLINE,
    }

    /** Một nét đã đặt vào toạ độ view, kèm độ dài để chia tiến độ. */
    private class Contour(val path: Path, val measure: PathMeasure, val length: Float)

    var text: CharSequence = ""
        set(value) {
            if (field == value) return
            field = value
            contentDescription = value
            rebuildContours()
        }

    private var textSizePx: Float
    private var mode = Mode.HANDWRITING
    private val contours = ArrayList<Contour>()
    private var totalLength = 0f

    private val handwritingTypeface: Typeface? by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.macintosh_skeletal_hello) }.getOrNull()
    }

    /** Tô các ống nét (chế độ HANDWRITING) hoặc tô đầy chữ (chế độ OUTLINE). */
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    /** Nét viền mảnh (chỉ chế độ OUTLINE). */
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.WHITE
    }

    /** Chữ đầy đủ (chế độ OUTLINE). */
    private val outlineFillPath = Path()

    /** Những nét đã viết xong, gộp lại để vẽ một lần (bóng không chồng lên chỗ nối). */
    private val writtenPath = Path().apply { fillType = Path.FillType.WINDING }
    private var writtenCount = 0
    private val framePath = Path().apply { fillType = Path.FillType.WINDING }
    private val partialPath = Path()

    /** 0..1: phần đường nét đã viết. */
    private var strokeProgress = 0f

    /** 0..1: độ đậm phần tô (chế độ OUTLINE). */
    private var fillProgress = 0f

    private var animator: ValueAnimator? = null
    private var playRequested = false
    private var playDelayMs = 0L

    init {
        val defaultSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, DEFAULT_TEXT_SIZE_SP, resources.displayMetrics,
        )
        // Mảng thuộc tính phải xếp tăng dần theo id: textSize (0x01010095) < text (0x0101014f).
        val typed = context.obtainStyledAttributes(
            attrs, intArrayOf(android.R.attr.textSize, android.R.attr.text), defStyleAttr, 0,
        )
        textSizePx = typed.getDimension(0, defaultSize)
        val xmlText = typed.getText(1)
        typed.recycle()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Bóng mềm giúp chữ trắng nổi trên mọi hình nền (bóng cho hình vẽ chỉ chạy GPU từ Android 9).
            val density = resources.displayMetrics.density
            fillPaint.setShadowLayer(SHADOW_RADIUS_DP * density, 0f, SHADOW_DY_DP * density, SHADOW_COLOR)
        }
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        if (xmlText != null) text = xmlText
    }

    /** Bắt đầu viết sau [startDelayMs]. Gọi trước khi view có kích thước cũng được. */
    fun play(startDelayMs: Long = 0L) {
        playRequested = true
        playDelayMs = startDelayMs
        startIfReady()
    }

    /** Hiện chữ hoàn chỉnh ngay, không chạy hiệu ứng. */
    fun showComplete() {
        playRequested = false
        animator?.cancel()
        animator = null
        strokeProgress = 1f
        fillProgress = 1f
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight = (textSizePx * HEIGHT_FACTOR).toInt() + paddingTop + paddingBottom
        setMeasuredDimension(
            resolveSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec),
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildContours()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (contours.isEmpty()) return
        when (mode) {
            Mode.HANDWRITING -> drawHandwriting(canvas)
            Mode.OUTLINE -> drawOutline(canvas)
        }
    }

    private fun drawHandwriting(canvas: Canvas) {
        var remaining = strokeProgress * totalLength
        var completed = 0
        for (contour in contours) {
            if (remaining < contour.length) break
            remaining -= contour.length
            completed++
        }
        if (completed < writtenCount) {
            writtenPath.rewind()
            writtenCount = 0
        }
        while (writtenCount < completed) {
            writtenPath.addPath(contours[writtenCount].path)
            writtenCount++
        }
        framePath.rewind()
        framePath.addPath(writtenPath)
        contours.getOrNull(completed)?.let { contour ->
            if (remaining > 0f) {
                // Hai cạnh của ống tính từ đầu nét, mỗi cạnh dài bằng nửa phần đã viết, rồi khép lại.
                val half = remaining / 2f
                partialPath.rewind()
                contour.measure.getSegment(contour.length - half, contour.length, partialPath, true)
                contour.measure.getSegment(0f, half, partialPath, false)
                partialPath.close()
                framePath.addPath(partialPath)
            }
        }
        fillPaint.alpha = 255
        canvas.drawPath(framePath, fillPaint)
    }

    private fun drawOutline(canvas: Canvas) {
        if (fillProgress > 0f) {
            fillPaint.alpha = (fillProgress * 255).toInt()
            canvas.drawPath(outlineFillPath, fillPaint)
        }
        // Viền mảnh mờ dần khi phần tô hiện lên, để chữ cuối cùng giống chữ thường.
        strokePaint.alpha = ((1f - fillProgress * OUTLINE_FADE) * 255).toInt()
        var remaining = strokeProgress * totalLength
        for (contour in contours) {
            if (remaining <= 0f) break
            if (remaining >= contour.length) {
                canvas.drawPath(contour.path, strokePaint)
            } else {
                partialPath.rewind()
                contour.measure.getSegment(0f, remaining, partialPath, true)
                canvas.drawPath(partialPath, strokePaint)
            }
            remaining -= contour.length
        }
    }

    private fun startIfReady() {
        if (!playRequested || contours.isEmpty()) return
        playRequested = false
        animator?.cancel()
        if (!animationsEnabled()) {
            showComplete()
            return
        }
        strokeProgress = 0f
        fillProgress = 0f
        invalidate()
        val strokeMs = if (mode == Mode.HANDWRITING) HANDWRITING_MS else OUTLINE_WRITE_MS
        val fillMs = if (mode == Mode.OUTLINE) OUTLINE_FILL_MS else 0L
        val totalMs = strokeMs + fillMs
        val strokeShare = strokeMs.toFloat() / totalMs
        val writing = PathInterpolator(0.35f, 0.1f, 0.35f, 1f)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = totalMs
            startDelay = playDelayMs
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                strokeProgress = writing.getInterpolation(min(1f, t / strokeShare))
                fillProgress = if (fillMs == 0L) 0f else max(0f, (t - strokeShare) / (1f - strokeShare))
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animator === animation) animator = null
                }
            })
            start()
        }
    }

    private fun animationsEnabled(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

    /** Dựng lại các nét theo chữ và kích thước view hiện tại. */
    private fun rebuildContours() {
        contours.clear()
        outlineFillPath.rewind()
        writtenPath.rewind()
        writtenCount = 0
        totalLength = 0f
        val availableWidth = (width - paddingLeft - paddingRight).toFloat()
        val availableHeight = (height - paddingTop - paddingBottom).toFloat()
        val value = text.toString()
        if (availableWidth <= 0f || availableHeight <= 0f || value.isBlank()) {
            invalidate()
            return
        }
        val handwriting = handwritingTypeface?.takeIf { value in SUPPORTED_GREETINGS }
        mode = if (handwriting != null) Mode.HANDWRITING else Mode.OUTLINE
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = handwriting ?: Typeface.create("sans-serif-light", Typeface.NORMAL)
            textSize = textSizePx
        }
        val raw = Path()
        textPaint.getTextPath(value, 0, value.length, 0f, 0f, raw)
        strokePaint.strokeWidth = OUTLINE_STROKE_DP * resources.displayMetrics.density
        val source = fitPath(raw, availableWidth, availableHeight)
        if (mode == Mode.OUTLINE) outlineFillPath.set(source)
        // Font chữ viết tay đã xếp nét theo thứ tự viết (cả chữ Arabic); font hệ thống thì đảo cho chữ RTL.
        val reverse = mode == Mode.OUTLINE && BidiFormatter.getInstance().isRtl(value)
        splitContours(source, reverse)
        invalidate()
        startIfReady()
    }

    /** Thu nhỏ nếu tràn, rồi canh giữa vùng nội dung. */
    private fun fitPath(path: Path, availableWidth: Float, availableHeight: Float): Path {
        val bounds = RectF()
        path.computeBounds(bounds, true)
        if (bounds.isEmpty) return path
        val inset = SHADOW_RADIUS_DP * resources.displayMetrics.density
        val fitScale = min(
            1f,
            min((availableWidth - inset * 2) / bounds.width(), (availableHeight - inset * 2) / bounds.height()),
        ).coerceAtLeast(MIN_SCALE)
        val matrix = Matrix().apply {
            setTranslate(-bounds.centerX(), -bounds.centerY())
            postScale(fitScale, fitScale)
            postTranslate(paddingLeft + availableWidth / 2f, paddingTop + availableHeight / 2f)
        }
        return Path().apply { path.transform(matrix, this) }
    }

    /** Tách đường thành từng nét theo thứ tự vẽ (giữ điểm đầu của từng nét). */
    private fun splitContours(path: Path, reverse: Boolean) {
        val measure = PathMeasure(path, false)
        val pieces = ArrayList<Path>()
        do {
            val length = measure.length
            if (length > 0f) {
                val piece = Path()
                measure.getSegment(0f, length, piece, true)
                piece.close()
                pieces.add(piece)
            }
        } while (measure.nextContour())
        if (reverse) pieces.reverse()
        pieces.forEach { piece ->
            val pieceMeasure = PathMeasure(piece, false)
            val length = pieceMeasure.length
            contours.add(Contour(piece, pieceMeasure, length))
            totalLength += length
        }
    }

    private companion object {
        const val DEFAULT_TEXT_SIZE_SP = 76f

        /** Chiều cao view so với cỡ chữ (chữ viết tay có nét lên/xuống dài). */
        const val HEIGHT_FACTOR = 1.6f
        const val OUTLINE_STROKE_DP = 1.5f
        const val MIN_SCALE = 0.01f

        const val HANDWRITING_MS = 2_400L
        const val OUTLINE_WRITE_MS = 1_800L
        const val OUTLINE_FILL_MS = 400L
        const val OUTLINE_FADE = 0.6f

        const val SHADOW_RADIUS_DP = 8f
        const val SHADOW_DY_DP = 1f
        val SHADOW_COLOR = Color.argb(77, 0, 0, 0)

        /**
         * Chữ chào có trong font cắt gọn (phải khớp GREETINGS trong tools/hello_font/make_hello_font.py).
         * Chữ khác dùng font hệ thống.
         */
        val SUPPORTED_GREETINGS = setOf(
            "Hello", "Hallo", "Hola", "Bonjour", "Halo", "Olá", "Привет", "Habari", "Merhaba",
            "Xin chào", "Báwo", "Sawubona", "你好", "नमस्ते", "안녕하세요", "مرحبًا",
        )
    }
}
