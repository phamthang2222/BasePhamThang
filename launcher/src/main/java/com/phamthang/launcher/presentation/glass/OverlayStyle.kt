package com.phamthang.launcher.presentation.glass

import androidx.core.content.ContextCompat
import com.phamthang.launcher.R

/**
 * Cách tô nền chung cho các lớp phủ có làm mờ màn Home (bảng chọn, tìm kiếm, folder).
 * Menu và hộp thoại không dùng: chúng chỉ phủ màu launcher_dialog_scrim.
 *
 * Có hai trường hợp, tuỳ [HomeBlurController.blursWallpaper]:
 * - Đọc được hình nền: phía sau đã có ảnh màn hình làm mờ, lớp phủ chỉ thêm một lớp tối trong suốt.
 * - Không đọc được hình nền: lớp phủ tự vẽ nền và dùng màu đậm hơn để chữ vẫn dễ đọc.
 */
internal object OverlayStyle {

    /** Độ đậm nền của lớp phủ khi phải tự vẽ. */
    private const val FLAT_BACKDROP_ALPHA = 0.9f

    /** Độ đậm ảnh nền mà lớp phủ toàn màn hình phải tự vẽ. */
    fun scrimBackdropAlpha(blurController: HomeBlurController): Float =
        if (blurController.blursWallpaper) 0f else FLAT_BACKDROP_ALPHA

    /** Tô lớp tối phủ toàn màn hình, nằm sau thẻ nội dung. */
    fun applyScrim(scrim: GlassView, blurController: HomeBlurController) {
        val colorRes = if (blurController.blursWallpaper) {
            R.color.launcher_overlay_scrim
        } else {
            R.color.launcher_overlay_scrim_flat
        }
        scrim.tintColor = ContextCompat.getColor(scrim.context, colorRes)
        scrim.backdropAlpha = scrimBackdropAlpha(blurController)
    }

    /** Tô thẻ kính chứa nội dung (bảng chọn): chỉ tự vẽ ảnh nền khi phía sau chưa mờ. */
    fun applyCard(card: GlassView, blurController: HomeBlurController) {
        card.backdropAlpha = if (blurController.blursWallpaper) 0f else 1f
    }
}
