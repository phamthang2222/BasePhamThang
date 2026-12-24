package com.phamthang.base.custome_view

import android.content.Context
import android.graphics.Matrix
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView
import kotlin.math.max

/**
 * Ảnh phủ kín khung như centerCrop nhưng luôn giữ phần đáy: màn thấp thì cắt bớt phía trên.
 * Dùng cho ảnh Splash và Intro, vì đáy ảnh có phần mờ dần vào nền, cắt mất sẽ lộ viền.
 */
class BottomCropImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    private val cropMatrix = Matrix()

    init {
        scaleType = ScaleType.MATRIX
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateCropMatrix()
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        updateCropMatrix()
    }

    override fun setImageResource(resId: Int) {
        super.setImageResource(resId)
        updateCropMatrix()
    }

    private fun updateCropMatrix() {
        val image = drawable ?: return
        val imageWidth = image.intrinsicWidth.toFloat()
        val imageHeight = image.intrinsicHeight.toFloat()
        if (width == 0 || height == 0 || imageWidth <= 0f || imageHeight <= 0f) return

        val scale = max(width / imageWidth, height / imageHeight)
        cropMatrix.setScale(scale, scale)
        cropMatrix.postTranslate((width - imageWidth * scale) / 2f, height - imageHeight * scale)
        imageMatrix = cropMatrix
    }
}
