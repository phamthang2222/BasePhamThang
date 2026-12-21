package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import com.phamthang.launcher.R

/**
 * Ô chứa một widget trên lưới: thẻ kính (con thứ nhất) đặt giữa vùng ô với tỉ lệ [aspect] (cao/rộng)
 * giống iOS (Nhỏ vuông, Vừa dài gấp đôi), nút xoá (con thứ hai) nằm ở góc trên trái của thẻ.
 */
class WidgetCellLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : ViewGroup(context, attrs) {

    /** Chiều cao mong muốn của thẻ so với chiều rộng; thẻ không cao quá vùng ô. */
    var aspect: Float = 1f
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    private val margin = resources.getDimensionPixelSize(R.dimen.launcher_widget_margin)
    private val badgeOffset = resources.getDimensionPixelSize(R.dimen.launcher_remove_badge_size) / 3

    init {
        clipChildren = false
        clipToPadding = false
    }

    val card: View? get() = getChildAt(0)
    private val badge: View? get() = getChildAt(1)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val availableWidth = (width - 2 * margin).coerceAtLeast(0)
        val availableHeight = (height - 2 * margin).coerceAtLeast(0)
        var cardWidth = availableWidth
        var cardHeight = (availableWidth * aspect).toInt()
        if (cardHeight > availableHeight) {
            cardHeight = availableHeight
            cardWidth = if (aspect > 0f) (availableHeight / aspect).toInt().coerceAtMost(availableWidth) else availableWidth
        }
        card?.measure(
            MeasureSpec.makeMeasureSpec(cardWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(cardHeight, MeasureSpec.EXACTLY),
        )
        badge?.let { measureChild(it, widthMeasureSpec, heightMeasureSpec) }
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val cardView = card ?: return
        val left = (width - cardView.measuredWidth) / 2
        val top = (height - cardView.measuredHeight) / 2
        cardView.layout(left, top, left + cardView.measuredWidth, top + cardView.measuredHeight)
        badge?.let {
            val badgeLeft = left - badgeOffset
            val badgeTop = top - badgeOffset
            it.layout(badgeLeft, badgeTop, badgeLeft + it.measuredWidth, badgeTop + it.measuredHeight)
        }
    }

    override fun shouldDelayChildPressedState(): Boolean = false
}
