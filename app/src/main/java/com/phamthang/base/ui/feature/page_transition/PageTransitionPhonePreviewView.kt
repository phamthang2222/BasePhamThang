package com.phamthang.base.ui.feature.page_transition

import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.phamthang.base.R
import com.phamthang.launcher.domain.model.home.PageTransition
import com.phamthang.launcher.presentation.motion.LauncherMotion
import com.phamthang.launcher.presentation.motion.PageTransitions

/**
 * Miniature rounded phone preview that loops between two Home screenshots
 * using the real [PageTransitions.apply] transformer.
 */
class PageTransitionPhonePreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val firstPage = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        setImageResource(R.drawable.img_transition_page_1)
    }

    private val secondPage = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        setImageResource(R.drawable.img_transition_page_2)
    }

    private var currentTransition: PageTransition = PageTransition.DEFAULT
    private var hasBoundTransition = false
    private var activePageIndex = -1
    private var animator: ValueAnimator? = null

    /** Called when the dominant visible page switches between 0 and 1. */
    var onActivePageChanged: ((Int) -> Unit)? = null

    init {
        setBackgroundResource(R.drawable.bg_transition_preview_frame)
        clipChildren = true
        clipToOutline = true
        // placePage() always puts the next page on the right, even in RTL languages.
        layoutDirection = LAYOUT_DIRECTION_LTR
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(firstPage, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(secondPage, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun setTransition(transition: PageTransition) {
        if (hasBoundTransition && currentTransition == transition) return
        currentTransition = transition
        hasBoundTransition = true
        setProgress(0f)
        if (isAttachedToWindow) {
            restartAnimation()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        restartAnimation()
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

    private fun restartAnimation() {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f, 1f, 0f, 0f).apply {
            duration = LOOP_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = LauncherMotion.STANDARD
            addUpdateListener { setProgress(it.animatedValue as Float) }
            start()
        }
    }

    private fun setProgress(progress: Float) {
        placePage(firstPage, -progress)
        placePage(secondPage, 1f - progress)
        val nextIndex = if (progress >= PAGE_SWITCH_THRESHOLD) 1 else 0
        if (nextIndex != activePageIndex) {
            activePageIndex = nextIndex
            onActivePageChanged?.invoke(nextIndex)
        }
    }

    /** Matches ViewPager2 positioning by adding the scroll offset after applying the transform. */
    private fun placePage(page: View, position: Float) {
        PageTransitions.apply(currentTransition, page, position)
        page.translationX += position * width
        page.visibility = if (position <= -1f || position >= 1f) View.INVISIBLE else View.VISIBLE
    }

    private companion object {
        const val LOOP_MS = 2600L
        const val PAGE_SWITCH_THRESHOLD = 0.5f
    }
}
