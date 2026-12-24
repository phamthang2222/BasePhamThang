package com.phamthang.launcher.presentation.home.options

import android.animation.ValueAnimator
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.PageTransition
import com.phamthang.launcher.presentation.motion.LauncherMotion
import com.phamthang.launcher.presentation.motion.PageTransitions

/**
 * Ô xem trước hiệu ứng chuyển trang: hai trang thu nhỏ lặp lại thao tác vuốt sang trang sau rồi quay về,
 * dùng đúng hàm biến đổi của [PageTransitions] như ViewPager2 thật và đúng lưới [grid] đang dùng.
 */
internal class TransitionPreviewView(
    context: Context,
    private val transition: PageTransition,
    grid: GridSize,
) : FrameLayout(context) {

    private val first = GridPreviewView(context, grid)
    private val second = GridPreviewView(
        context,
        grid,
        ContextCompat.getColor(context, R.color.launcher_preview_screen_alt),
    )
    private var animator: ValueAnimator? = null

    init {
        clipChildren = true
        // placePage() luôn đặt trang sau ở bên phải, kể cả khi máy dùng ngôn ngữ viết từ phải sang trái.
        layoutDirection = LAYOUT_DIRECTION_LTR
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(first, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(second, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator = ValueAnimator.ofFloat(0f, 1f, 1f, 0f, 0f).apply {
            duration = LOOP_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = LauncherMotion.STANDARD
            addUpdateListener { setProgress(it.animatedValue as Float) }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        setProgress(0f)
    }

    /** progress 0 = trang đầu ở giữa, 1 = trang sau ở giữa. */
    private fun setProgress(progress: Float) {
        placePage(first, -progress)
        placePage(second, 1f - progress)
    }

    /** ViewPager2 dời trang theo vị trí cuộn rồi mới áp dụng biến đổi; ở đây cộng phần dời đó vào. */
    private fun placePage(page: View, position: Float) {
        PageTransitions.apply(transition, page, position)
        page.translationX += position * width
        page.visibility = if (position <= -1f || position >= 1f) View.INVISIBLE else View.VISIBLE
    }

    private companion object {
        const val LOOP_MS = 2600L
    }
}
