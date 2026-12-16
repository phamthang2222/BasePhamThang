package com.phamthang.launcher.ui.widget

import android.content.Context
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import com.phamthang.launcher.model.HomeLayout

/**
 * Lưới ô cố định dùng cho trang Home và Dock.
 *
 * Mỗi con đặt theo [LayoutParams.cellX]/[LayoutParams.cellY] (tính theo ô) nên có thể có ô trống.
 * Khi [centerCount] > 0 (Dock), [centerCount] ô đầu được căn giữa theo chiều ngang.
 * Gọi [updatePositions] với animate = true để các icon trượt mượt tới ô mới (khi kéo thả).
 */
class CellLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : ViewGroup(context, attrs) {

    var columns: Int = HomeLayout.COLUMNS
        private set
    var rows: Int = HomeLayout.ROWS
        private set

    /** Số ô dùng để căn giữa (Dock); 0 = không căn giữa. */
    var centerCount: Int = 0
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    var cellWidth: Int = 0
        private set
    var cellHeight: Int = 0
        private set

    private var animateNextLayout = false

    init {
        clipChildren = false
        clipToPadding = false
    }

    fun configure(columns: Int, rows: Int) {
        this.columns = columns.coerceAtLeast(1)
        this.rows = rows.coerceAtLeast(1)
        requestLayout()
    }

    /** Đổi vị trí các con trong [block]; animate = true để chúng trượt tới chỗ mới. */
    fun updatePositions(animate: Boolean, block: () -> Unit) {
        block()
        animateNextLayout = animate
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        cellWidth = (width - paddingLeft - paddingRight).coerceAtLeast(0) / columns
        val exactHeight = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY

        if (exactHeight) {
            val height = MeasureSpec.getSize(heightMeasureSpec)
            cellHeight = (height - paddingTop - paddingBottom).coerceAtLeast(0) / rows
            forEachChild { child, lp ->
                child.measure(
                    MeasureSpec.makeMeasureSpec(cellWidth * lp.spanX, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(cellHeight * lp.spanY, MeasureSpec.EXACTLY),
                )
            }
            setMeasuredDimension(width, height)
        } else {
            // Dock: chiều cao hàng theo con cao nhất.
            var maxHeight = 0
            forEachChild { child, lp ->
                child.measure(
                    MeasureSpec.makeMeasureSpec(cellWidth * lp.spanX, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                )
                maxHeight = maxOf(maxHeight, child.measuredHeight / lp.spanY)
            }
            cellHeight = maxOf(maxHeight, (suggestedMinimumHeight - paddingTop - paddingBottom) / rows)
            forEachChild { child, lp ->
                if (child.measuredHeight != cellHeight * lp.spanY) {
                    child.measure(
                        MeasureSpec.makeMeasureSpec(cellWidth * lp.spanX, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(cellHeight * lp.spanY, MeasureSpec.EXACTLY),
                    )
                }
            }
            setMeasuredDimension(width, cellHeight * rows + paddingTop + paddingBottom)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val offsetX = centerOffset(centerCount)
        val animate = animateNextLayout
        animateNextLayout = false
        forEachChild { child, lp ->
            val oldLeft = child.left
            val oldTop = child.top
            val wasLaidOut = child.width > 0
            val left = paddingLeft + offsetX + lp.cellX * cellWidth
            val top = paddingTop + lp.cellY * cellHeight
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
            if (animate && wasLaidOut && (oldLeft != left || oldTop != top)) {
                child.translationX += (oldLeft - left).toFloat()
                child.translationY += (oldTop - top).toFloat()
                child.animate()
                    .translationX(0f)
                    .translationY(0f)
                    .setDuration(REORDER_DURATION_MS)
                    .setInterpolator(REORDER_INTERPOLATOR)
                    .start()
            } else if (!animate) {
                child.animate().cancel()
                child.translationX = 0f
                child.translationY = 0f
            }
        }
    }

    /** Ô (x, y) dưới điểm có toạ độ trong view này; luôn nằm trong lưới. */
    fun cellAt(localX: Float, localY: Float): Pair<Int, Int> {
        if (cellWidth <= 0 || cellHeight <= 0) return 0 to 0
        val x = ((localX - paddingLeft) / cellWidth).toInt().coerceIn(0, columns - 1)
        val y = ((localY - paddingTop) / cellHeight).toInt().coerceIn(0, rows - 1)
        return x to y
    }

    /** Vị trí chèn khi có [count] ô được căn giữa (Dock). */
    fun slotAt(localX: Float, count: Int): Int {
        if (cellWidth <= 0 || count <= 0) return 0
        val offset = centerOffset(count)
        return ((localX - paddingLeft - offset) / cellWidth).toInt().coerceIn(0, count - 1)
    }

    /** Khung của ô trên màn hình (toạ độ screen). */
    fun cellRectOnScreen(cellX: Int, cellY: Int, count: Int = centerCount): Rect {
        val location = IntArray(2)
        getLocationOnScreen(location)
        val left = location[0] + paddingLeft + centerOffset(count) + cellX * cellWidth
        val top = location[1] + paddingTop + cellY * cellHeight
        return Rect(left, top, left + cellWidth, top + cellHeight)
    }

    private fun centerOffset(count: Int): Int =
        if (count in 1 until columns) (columns - count) * cellWidth / 2 else 0

    private inline fun forEachChild(action: (View, LayoutParams) -> Unit) {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            action(child, child.layoutParams as LayoutParams)
        }
    }

    override fun checkLayoutParams(p: ViewGroup.LayoutParams?): Boolean = p is LayoutParams

    override fun generateDefaultLayoutParams(): ViewGroup.LayoutParams = LayoutParams(0, 0)

    override fun generateLayoutParams(attrs: AttributeSet?): ViewGroup.LayoutParams = LayoutParams(0, 0)

    override fun generateLayoutParams(p: ViewGroup.LayoutParams?): ViewGroup.LayoutParams = LayoutParams(0, 0)

    override fun shouldDelayChildPressedState(): Boolean = false

    class LayoutParams(
        var cellX: Int,
        var cellY: Int,
        var spanX: Int = 1,
        var spanY: Int = 1,
    ) : ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)

    private companion object {
        const val REORDER_DURATION_MS = 200L
        val REORDER_INTERPOLATOR = DecelerateInterpolator(1.5f)
    }
}
