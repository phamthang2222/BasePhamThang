package com.phamthang.launcher.ui.motion

import android.view.View
import com.phamthang.launcher.model.PageTransition
import kotlin.math.abs

/**
 * Bốn hiệu ứng chuyển trang cho ViewPager2 của màn Home.
 *
 * Tham số position theo quy ước của ViewPager2: 0 = trang đang ở giữa, -1 = lệch hẳn sang trái, 1 = sang phải.
 * Mỗi lần gọi đều đặt lại toàn bộ thuộc tính trước, nên đổi hiệu ứng giữa chừng không để lại trạng thái cũ.
 */
object PageTransitions {

    /** Biến đổi [page] theo hiệu ứng [transition] tại vị trí [position]. */
    fun apply(transition: PageTransition, page: View, position: Float) {
        reset(page)
        if (position <= -1f || position >= 1f) return
        when (transition) {
            PageTransition.DEFAULT -> Unit
            PageTransition.FLIP -> flip(page, position)
            PageTransition.ZOOM_IN -> zoomIn(page, position)
            PageTransition.FADE -> fade(page, position)
        }
    }

    /** Trả trang về trạng thái bình thường. */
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

    /** Lật trang 3D quanh trục dọc ở giữa; ẩn khi vượt quá 90° để không thấy mặt sau bị lật ngược. */
    private fun flip(page: View, position: Float) {
        page.cameraDistance = FLIP_CAMERA_DISTANCE * page.resources.displayMetrics.density
        page.pivotX = page.width / 2f
        page.translationX = -page.width * position
        page.rotationY = FLIP_MAX_ROTATION * position
        page.alpha = if (abs(position) > FLIP_HIDE_THRESHOLD) 0f else 1f
    }

    /** Trang thu nhỏ (0.85 → 1) và mờ dần (0.5 → 1) khi rời khỏi giữa màn hình. */
    private fun zoomIn(page: View, position: Float) {
        val factor = 1f - abs(position)
        val scale = ZOOM_MIN_SCALE + (1f - ZOOM_MIN_SCALE) * factor
        page.scaleX = scale
        page.scaleY = scale
        page.alpha = ZOOM_MIN_ALPHA + (1f - ZOOM_MIN_ALPHA) * factor
    }

    /** Giữ hai trang chồng tại chỗ và hoà mờ chéo theo khoảng cách. */
    private fun fade(page: View, position: Float) {
        page.translationX = -page.width * position
        page.alpha = 1f - abs(position)
    }

    private const val FLIP_CAMERA_DISTANCE = 8000f
    private const val FLIP_MAX_ROTATION = -180f
    private const val FLIP_HIDE_THRESHOLD = 0.5f
    private const val ZOOM_MIN_SCALE = 0.85f
    private const val ZOOM_MIN_ALPHA = 0.5f
}
