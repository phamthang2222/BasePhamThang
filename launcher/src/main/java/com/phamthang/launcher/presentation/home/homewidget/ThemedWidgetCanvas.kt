package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.WidgetColors
import kotlin.math.min

/**
 * Lớp nội dung của widget theo theme. Lớp con vẽ bằng toạ độ của frame Figma (2x2 là 156x156,
 * 2x4 là 328x133, 4x4 là 328x339); lớp này lo co giãn cho vừa thẻ thật trên mọi lưới.
 */
internal abstract class ThemedWidgetCanvas(context: Context) : ViewGroup(context) {

    protected var snapshot = WidgetSnapshot()
        private set
    protected var size = WidgetSize.SMALL
        private set
    protected var colors = WidgetColors(0, 0, 0, 0, 0)
        private set

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()
    private val bold: Typeface = ResourcesCompat.getFont(context, R.font.launcher_inter_bold) ?: Typeface.DEFAULT_BOLD
    private val semibold: Typeface =
        ResourcesCompat.getFont(context, R.font.launcher_inter_semibold) ?: Typeface.DEFAULT_BOLD

    init {
        setWillNotDraw(false)
    }

    /** Đổ dữ liệu mới rồi vẽ lại. */
    fun render(snapshot: WidgetSnapshot, size: WidgetSize, colors: WidgetColors) {
        this.snapshot = snapshot
        this.size = size
        this.colors = colors
        onRender()
        requestLayout()
        invalidate()
    }

    /** Lớp con cập nhật view con và [getContentDescription] theo dữ liệu mới. */
    protected abstract fun onRender()

    /** Vẽ nội dung theo toạ độ Figma của cỡ hiện tại. */
    protected abstract fun drawContent(canvas: Canvas)

    /** Khung của view con [child] theo toạ độ Figma; null là không hiện. */
    protected open fun childBounds(child: View): RectF? = null

    private val designWidth: Float get() = if (size == WidgetSize.SMALL) SMALL_SIDE else WIDE_WIDTH
    private val designHeight: Float
        get() = when (size) {
            WidgetSize.SMALL -> SMALL_SIDE
            WidgetSize.MEDIUM -> MEDIUM_HEIGHT
            WidgetSize.LARGE -> LARGE_HEIGHT
        }

    private fun scaleFor(width: Int, height: Int): Float = min(width / designWidth, height / designHeight)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        val scale = scaleFor(width, height)
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val bounds = childBounds(child)
            child.measure(
                MeasureSpec.makeMeasureSpec(((bounds?.width() ?: 0f) * scale).toInt(), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(((bounds?.height() ?: 0f) * scale).toInt(), MeasureSpec.EXACTLY),
            )
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val scale = scaleFor(width, height)
        val offsetX = (width - designWidth * scale) / 2f
        val offsetY = (height - designHeight * scale) / 2f
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val bounds = childBounds(child)
            val left = (offsetX + (bounds?.left ?: 0f) * scale).toInt()
            val top = (offsetY + (bounds?.top ?: 0f) * scale).toInt()
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
        }
    }

    final override fun onDraw(canvas: Canvas) {
        val scale = scaleFor(width, height)
        if (scale <= 0f) return
        canvas.save()
        canvas.translate((width - designWidth * scale) / 2f, (height - designHeight * scale) / 2f)
        canvas.scale(scale, scale)
        drawContent(canvas)
        canvas.restore()
    }

    /** Vẽ chữ có tâm ở ([cx], [cy]); chữ dài hơn [maxWidth] (tuỳ ngôn ngữ máy) thì tự nhỏ lại. */
    protected fun Canvas.text(
        value: String,
        cx: Float,
        cy: Float,
        textSize: Float,
        @ColorInt color: Int,
        maxWidth: Float,
        isBold: Boolean = false,
    ) {
        textPaint.typeface = if (isBold) bold else semibold
        textPaint.color = color
        textPaint.textSize = textSize
        val width = textPaint.measureText(value)
        if (width > maxWidth) textPaint.textSize = textSize * maxWidth / width
        // Canh theo chiều cao chữ hoa và chữ số để tâm chữ khớp với Figma.
        drawText(value, cx, cy + textPaint.textSize * HALF_CAP_HEIGHT, textPaint)
    }

    /** Vẽ khung bo góc đặc màu. */
    protected fun Canvas.box(left: Float, top: Float, right: Float, bottom: Float, radius: Float, @ColorInt color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        rect.set(left, top, right, bottom)
        drawRoundRect(rect, radius, radius, paint)
    }

    /** Vẽ nhãn dạng viên thuốc: nền surface, chữ ở giữa. */
    protected fun Canvas.pill(
        value: String,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        textSize: Float,
        @ColorInt color: Int,
        isBold: Boolean = false,
    ) {
        box(left, top, right, bottom, (bottom - top) / 2f, colors.surface)
        text(value, (left + right) / 2f, (top + bottom) / 2f, textSize, color, right - left - PILL_PADDING, isBold)
    }

    protected fun Canvas.disc(cx: Float, cy: Float, radius: Float, @ColorInt color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        drawCircle(cx, cy, radius, paint)
    }

    /** Vẽ cung tròn bắt đầu từ 12 giờ theo chiều kim đồng hồ. */
    protected fun Canvas.arc(cx: Float, cy: Float, radius: Float, stroke: Float, sweep: Float, @ColorInt color: Int) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = stroke
        paint.color = color
        rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        drawArc(rect, START_ANGLE, sweep, false, paint)
    }

    /** Màu [color] với độ đậm nhân thêm [fraction]. */
    @ColorInt
    protected fun faded(@ColorInt color: Int, fraction: Float): Int =
        ColorUtils.setAlphaComponent(color, ((color ushr ALPHA_SHIFT) * fraction).toInt())

    private companion object {
        const val SMALL_SIDE = 156f
        const val WIDE_WIDTH = 328f
        const val MEDIUM_HEIGHT = 133.17f
        const val LARGE_HEIGHT = 339f
        const val HALF_CAP_HEIGHT = 0.364f
        const val PILL_PADDING = 12f
        const val START_ANGLE = -90f
        const val ALPHA_SHIFT = 24
    }
}
