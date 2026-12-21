package com.phamthang.launcher.glass

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R

/**
 * Khung "kính mờ" kiểu iOS: vẽ phần hình nền đã làm mờ nằm ngay sau view, phủ lớp màu
 * trong suốt và viền sáng mảnh. Nếu không có ảnh nền mờ (không đọc được hình nền) thì chỉ còn
 * lớp màu, vẫn giữ được cảm giác kính.
 *
 * Thuộc tính XML: glassCornerRadius, glassTint, glassStroke, glassBackdropAlpha, glassSquare.
 */
class GlassView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    var cornerRadius: Float = 0f
        set(value) {
            field = value
            invalidateOutline()
            invalidate()
        }

    var tintColor: Int
        get() = tintPaint.color
        set(value) {
            tintPaint.color = value
            invalidate()
        }

    var strokeColor: Int
        get() = strokePaint.color
        set(value) {
            strokePaint.color = value
            invalidate()
        }

    /** Độ đậm của ảnh nền mờ (0 = không vẽ ảnh nền, chỉ còn lớp màu). */
    var backdropAlpha: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    /** true: vẽ bản mờ đậm của hình nền (nền Thư viện ứng dụng). */
    var strongBackdrop: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    /** true: chiều cao luôn bằng chiều rộng. */
    var isSquare: Boolean = false
        set(value) {
            field = value
            requestLayout()
        }

    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val bounds = RectF()
    private var cachedHost: GlassBackdropHost? = null
    private val srcRect = Rect()
    private val dstRect = Rect()
    private val location = IntArray(2)

    init {
        setWillNotDraw(false)
        val defaultStroke = context.resources.getDimension(R.dimen.launcher_glass_stroke_width)
        val array = context.obtainStyledAttributes(attrs, R.styleable.GlassView)
        try {
            cornerRadius = array.getDimension(R.styleable.GlassView_glassCornerRadius, 0f)
            tintPaint.color = array.getColor(
                R.styleable.GlassView_glassTint,
                ContextCompat.getColor(context, R.color.launcher_glass_fill),
            )
            strokePaint.color = array.getColor(
                R.styleable.GlassView_glassStroke,
                ContextCompat.getColor(context, R.color.launcher_glass_stroke),
            )
            strokePaint.strokeWidth = defaultStroke
            backdropAlpha = array.getFloat(R.styleable.GlassView_glassBackdropAlpha, 1f)
            isSquare = array.getBoolean(R.styleable.GlassView_glassSquare, false)
            strongBackdrop = array.getBoolean(R.styleable.GlassView_glassStrongBackdrop, false)
        } finally {
            array.recycle()
        }
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, cornerRadius)
            }
        }
        clipToOutline = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (isSquare) {
            super.onMeasure(widthMeasureSpec, widthMeasureSpec)
        } else {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        bounds.set(0f, 0f, w.toFloat(), h.toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        drawBackdrop(canvas)
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, tintPaint)
        if (strokePaint.color != 0 && strokePaint.strokeWidth > 0f) {
            val inset = strokePaint.strokeWidth / 2f
            val radius = (cornerRadius - inset).coerceAtLeast(0f)
            canvas.drawRoundRect(inset, inset, width - inset, height - inset, radius, radius, strokePaint)
        }
        super.onDraw(canvas)
    }

    private fun drawBackdrop(canvas: Canvas) {
        if (backdropAlpha <= 0f) return
        val backdrop = findHost()?.glassBackdrop ?: return
        getLocationOnScreen(location)
        val screen = CropRect(location[0], location[1], location[0] + width, location[1] + height)
        val bitmap = if (strongBackdrop) backdrop.strongBitmap else backdrop.bitmap
        val src = CropMath.screenToBitmap(
            screen,
            backdrop.screenWidth,
            backdrop.screenHeight,
            bitmap.width,
            bitmap.height,
        )
        if (src.width <= 0 || src.height <= 0) return
        srcRect.set(src.left, src.top, src.right, src.bottom)
        dstRect.set(0, 0, width, height)
        bitmapPaint.alpha = (backdropAlpha * MAX_ALPHA).toInt()
        // Không cần clipPath (tốn và răng cưa): view đã được cắt theo outline bo góc bằng phần cứng.
        canvas.drawBitmap(bitmap, srcRect, dstRect, bitmapPaint)
    }

    private fun findHost(): GlassBackdropHost? {
        cachedHost?.let { return it }
        var current: Context? = context
        while (current != null) {
            if (current is GlassBackdropHost) return current.also { cachedHost = it }
            current = (current as? ContextWrapper)?.baseContext
        }
        return null
    }

    companion object {
        private const val MAX_ALPHA = 255

        /** Vẽ lại mọi [GlassView] bên dưới [root], gọi khi ảnh nền mờ thay đổi. */
        fun invalidateAll(root: View) {
            if (root is GlassView) root.invalidate()
            if (root is android.view.ViewGroup) {
                for (i in 0 until root.childCount) invalidateAll(root.getChildAt(i))
            }
        }
    }
}
