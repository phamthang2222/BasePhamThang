package com.phamthang.base.ui.feature.theme

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout

/**
 * Khung xem trước widget: nội dung luôn được xếp ở cỡ như trên Home rồi thu nhỏ cho vừa khung,
 * nên chữ và lề trong ảnh xem trước giữ đúng tỉ lệ ở mọi kích thước thẻ.
 */
class ScaledPreviewLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    /** Chiều rộng của widget khi nằm trên Home (dp). */
    var contentWidthDp: Int = SMALL_WIDTH_DP
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    init {
        clipChildren = false
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val contentWidth = (contentWidthDp * resources.displayMetrics.density).toInt()
        if (measuredWidth == 0 || contentWidth == 0) return
        val scale = measuredWidth / contentWidth.toFloat()
        for (i in 0 until childCount) {
            getChildAt(i).apply {
                measure(
                    MeasureSpec.makeMeasureSpec(contentWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec((this@ScaledPreviewLayout.measuredHeight / scale).toInt(), MeasureSpec.EXACTLY),
                )
                pivotX = 0f
                pivotY = 0f
                scaleX = scale
                scaleY = scale
            }
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            child.layout(0, 0, child.measuredWidth, child.measuredHeight)
        }
    }

    companion object {
        const val SMALL_WIDTH_DP = 156
        const val MEDIUM_WIDTH_DP = 328
    }
}
