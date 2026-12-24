package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import com.phamthang.launcher.R

/**
 * Ô chứa một widget trên lưới: thẻ kính (con thứ nhất) đặt giữa vùng ô với tỉ lệ [aspect] (cao/rộng)
 * giống iOS (Nhỏ vuông, Vừa dài gấp đôi), nút xoá (con thứ hai)
 * và ô chọn (con thứ ba) nằm ở góc trên trái của thẻ.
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
    private val labelGap = (4 * resources.displayMetrics.density).toInt()
    private val badgeOffset = resources.getDimensionPixelSize(R.dimen.launcher_remove_badge_size) / 3
    private val checkboxOffsetX = resources.getDimensionPixelOffset(R.dimen.launcher_checkbox_widget_offset_x)
    private val checkboxOffsetY = resources.getDimensionPixelOffset(R.dimen.launcher_checkbox_widget_offset_y)

    init {
        clipChildren = false
        clipToPadding = false
    }

    val card: View? get() = getChildAt(0)
    private val badge: View? get() = getChildAt(1)
    private val checkbox: View? get() = getChildAt(2)
    private val label: View? get() = getChildAt(3)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val availableWidth = (width - 2 * margin).coerceAtLeast(0)
        var availableHeight = (height - 2 * margin).coerceAtLeast(0)
        val labelView = label?.takeIf { it.visibility != View.GONE }
        if (labelView != null) {
            labelView.measure(
                MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
            )
            availableHeight = (availableHeight - labelView.measuredHeight - labelGap).coerceAtLeast(0)
        }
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
        checkbox?.let { measureChild(it, widthMeasureSpec, heightMeasureSpec) }
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val cardView = card ?: return
        val labelView = label?.takeIf { it.visibility != View.GONE }
        val totalHeight = cardView.measuredHeight + if (labelView != null) labelGap + labelView.measuredHeight else 0
        val left = (width - cardView.measuredWidth) / 2
        val top = (height - totalHeight) / 2
        cardView.layout(left, top, left + cardView.measuredWidth, top + cardView.measuredHeight)
        badge?.let {
            val badgeLeft = left - badgeOffset
            val badgeTop = top - badgeOffset
            it.layout(badgeLeft, badgeTop, badgeLeft + it.measuredWidth, badgeTop + it.measuredHeight)
        }
        checkbox?.let {
            val checkboxLeft = left + checkboxOffsetX
            val checkboxTop = top + checkboxOffsetY
            it.layout(checkboxLeft, checkboxTop, checkboxLeft + it.measuredWidth, checkboxTop + it.measuredHeight)
        }
        labelView?.let {
            val labelLeft = (width - it.measuredWidth) / 2
            val labelTop = top + cardView.measuredHeight + labelGap
            it.layout(labelLeft, labelTop, labelLeft + it.measuredWidth, labelTop + it.measuredHeight)
        }
    }

    override fun shouldDelayChildPressedState(): Boolean = false
}
