package com.phamthang.launcher.ui.motion

import android.view.animation.Interpolator
import android.view.animation.PathInterpolator

/**
 * Đường cong và thời lượng chuyển động dùng chung, để mọi hiệu ứng của launcher có cùng "nhịp"
 * giống iOS: bắt đầu nhanh, dừng mềm, không giật ở cuối.
 */
object LauncherMotion {
    /** Ease-out mạnh, gần với spring mặc định của iOS (không nảy). */
    val EMPHASIZED: Interpolator = PathInterpolator(0.2f, 0.9f, 0.1f, 1f)

    /** Chuyển động chuẩn cho các view dời chỗ trên lưới. */
    val STANDARD: Interpolator = PathInterpolator(0.25f, 0.8f, 0.25f, 1f)

    /** Biến mất: tăng tốc nhẹ về cuối. */
    val EXIT: Interpolator = PathInterpolator(0.4f, 0f, 1f, 1f)

    const val REORDER_MS = 260L
    const val SETTLE_MS = 300L
    const val FADE_MS = 160L
    const val OVERLAY_IN_MS = 220L
    const val OVERLAY_OUT_MS = 180L
}
