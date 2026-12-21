package com.phamthang.launcher.ui.motion

import android.view.View
import androidx.viewpager2.widget.ViewPager2
import com.phamthang.launcher.model.PageTransition
import kotlin.math.abs

/**
 * Năm hiệu ứng chuyển trang cho ViewPager2 của màn Home.
 *
 * [position] theo quy ước của ViewPager2: 0 = trang đang ở giữa, -1 = lệch hẳn sang trái, 1 = sang phải.
 * Mỗi lần gọi đều đặt lại toàn bộ thuộc tính trước, nên đổi hiệu ứng giữa chừng không để lại trạng thái cũ.
 */
object PageTransitions {

    fun transformer(transition: PageTransition): ViewPager2.PageTransformer =
        ViewPager2.PageTransformer { page, position -> apply(transition, page, position) }

    fun apply(transition: PageTransition, page: View, position: Float) {
        reset(page)
        if (position <= -1f || position >= 1f) return
        when (transition) {
            PageTransition.SLIDE -> Unit
            PageTransition.CUBE -> cube(page, position)
            PageTransition.DEPTH -> depth(page, position)
            PageTransition.ZOOM -> zoom(page, position)
            PageTransition.STACK -> stack(page, position)
        }
    }

    private fun reset(page: View) {
        page.alpha = 1f
        page.translationX = 0f
        page.translationZ = 0f
        page.scaleX = 1f
        page.scaleY = 1f
        page.rotationY = 0f
        page.pivotX = page.width / 2f
        page.pivotY = page.height / 2f
    }

    /** Hai trang là hai mặt kề nhau của khối hộp, xoay quanh cạnh chung. */
    private fun cube(page: View, position: Float) {
        page.cameraDistance = CUBE_CAMERA_DISTANCE * page.resources.displayMetrics.density
        page.pivotX = if (position < 0f) page.width.toFloat() else 0f
        page.rotationY = CUBE_MAX_ROTATION * position
    }

    /** Trang bên trái trượt bình thường; trang bên phải đứng yên phía sau, thu nhỏ và mờ dần. */
    private fun depth(page: View, position: Float) {
        if (position <= 0f) return
        page.alpha = 1f - position
        page.translationX = -page.width * position
        page.translationZ = -1f
        val scale = DEPTH_MIN_SCALE + (1f - DEPTH_MIN_SCALE) * (1f - position)
        page.scaleX = scale
        page.scaleY = scale
    }

    /** Trang vẫn trượt nhưng thu nhỏ và mờ đi khi rời giữa màn hình. */
    private fun zoom(page: View, position: Float) {
        val distance = abs(position)
        val scale = 1f - (1f - ZOOM_MIN_SCALE) * distance
        page.scaleX = scale
        page.scaleY = scale
        page.alpha = 1f - (1f - ZOOM_MIN_ALPHA) * distance
    }

    /** Trang bên phải trượt đè lên; trang bên trái đứng yên phía dưới, lùi nhẹ và tối đi như xếp bài. */
    private fun stack(page: View, position: Float) {
        if (position >= 0f) return
        page.translationX = -page.width * position
        page.translationZ = -1f
        val scale = 1f + (1f - STACK_MIN_SCALE) * position
        page.scaleX = scale
        page.scaleY = scale
        page.alpha = 1f + (1f - STACK_MIN_ALPHA) * position
    }

    private const val CUBE_CAMERA_DISTANCE = 8000f
    private const val CUBE_MAX_ROTATION = 90f
    private const val DEPTH_MIN_SCALE = 0.75f
    private const val ZOOM_MIN_SCALE = 0.85f
    private const val ZOOM_MIN_ALPHA = 0.5f
    private const val STACK_MIN_SCALE = 0.9f
    private const val STACK_MIN_ALPHA = 0.4f
}
