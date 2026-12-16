package com.phamthang.launcher.glass

import android.app.Activity
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View
import com.phamthang.launcher.R

/**
 * Làm mờ cả màn Home khi mở lớp phủ (menu nhấn giữ, tìm kiếm).
 *
 * - Android 12+: làm mờ lưới icon bằng RenderEffect và làm mờ hình nền phía sau cửa sổ
 *   (nếu máy bật "blur giữa các cửa sổ").
 * - Android cũ hơn: lớp phủ tự vẽ ảnh nền mờ của [GlassBackdrop] nên ở đây không cần làm gì.
 *
 * Nhiều lớp phủ có thể cùng yêu cầu (ví dụ menu mở trên màn tìm kiếm): chỉ bỏ mờ khi
 * không còn lớp nào cần.
 */
class HomeBlurController(
    private val activity: Activity,
    private val content: View,
) {
    private val radiusPx = activity.resources.getDimension(R.dimen.launcher_overlay_blur_radius)
    private val owners = mutableSetOf<Any>()

    /** true nếu hệ thống tự làm mờ được hình nền sau cửa sổ; khi đó lớp phủ không cần vẽ ảnh nền mờ. */
    val blursWallpaper: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            activity.windowManager.isCrossWindowBlurEnabled

    fun setBlurred(owner: Any, blurred: Boolean) {
        val wasBlurred = owners.isNotEmpty()
        if (blurred) owners.add(owner) else owners.remove(owner)
        val isBlurred = owners.isNotEmpty()
        if (wasBlurred != isBlurred) apply(isBlurred)
    }

    private fun apply(blurred: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        content.setRenderEffect(
            if (blurred) RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP) else null
        )
        if (activity.windowManager.isCrossWindowBlurEnabled) {
            activity.window.setBackgroundBlurRadius(if (blurred) radiusPx.toInt() else 0)
        }
    }
}
