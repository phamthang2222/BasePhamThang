package com.phamthang.launcher.presentation.motion

import android.view.View
import com.phamthang.launcher.domain.model.home.PageTransition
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

    /**
     * Flip: hai trang là hai mặt kề nhau của khối lập phương, xoay quanh cạnh chung giữa chúng.
     * Khoảng cách camera tính theo bề rộng trang để ô xem trước nhỏ có cùng phối cảnh với màn Home thật.
     */
    private fun flip(page: View, position: Float) {
        if (page.width == 0) return
        // Ở ngôn ngữ viết từ phải sang trái, ViewPager2 đặt trang sau (position > 0) ở bên trái.
        val isRtl = page.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val side = if (isRtl) -position else position
        page.cameraDistance = page.width * FLIP_CAMERA_WIDTHS *
            page.resources.displayMetrics.densityDpi / CAMERA_UNITS_PER_INCH
        page.pivotX = if (side < 0f) page.width.toFloat() else 0f
        page.rotationY = FLIP_FACE_ANGLE * side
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

    /** Góc giữa hai mặt kề nhau của khối lập phương. */
    private const val FLIP_FACE_ANGLE = 90f

    /** Camera cách màn hình bao nhiêu lần bề rộng trang; số càng nhỏ phối cảnh càng mạnh. */
    private const val FLIP_CAMERA_WIDTHS = 2f

    /** Android đổi cameraDistance sang pixel theo quy ước 72 đơn vị = 1 inch. */
    private const val CAMERA_UNITS_PER_INCH = 72f

    private const val ZOOM_MIN_SCALE = 0.85f
    private const val ZOOM_MIN_ALPHA = 0.5f
}
