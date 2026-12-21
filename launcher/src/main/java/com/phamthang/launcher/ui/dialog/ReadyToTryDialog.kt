package com.phamthang.launcher.ui.dialog

import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ViewLauncherReadyDialogBinding
import com.phamthang.launcher.glass.HomeBlurController
import com.phamthang.launcher.ui.motion.LauncherMotion

/**
 * Hộp thoại kính "Ready to try it out?" thay cho banner cũ: hiện khi app chưa là
 * Màn hình chính mặc định. "Đặt làm mặc định" mở hộp thoại hệ thống, "Để sau" chỉ đóng lần này.
 */
class ReadyToTryDialog(
    private val root: FrameLayout,
    private val blurController: HomeBlurController,
) {
    private var binding: ViewLauncherReadyDialogBinding? = null

    val isShowing: Boolean get() = binding != null

    fun show(onSetDefault: () -> Unit) {
        if (isShowing) return
        val context = root.context
        val view = ViewLauncherReadyDialogBinding.inflate(LayoutInflater.from(context), root, false)
        val flat = !blurController.blursWallpaper
        view.readyBackdrop.tintColor = ContextCompat.getColor(
            context,
            if (flat) R.color.launcher_overlay_scrim_flat else R.color.launcher_overlay_scrim,
        )
        view.readyBackdrop.backdropAlpha = if (flat) FLAT_BACKDROP_ALPHA else 0f
        view.readyCard.backdropAlpha = if (flat) 1f else 0f
        view.btnReadySetDefault.setOnClickListener {
            dismiss()
            onSetDefault()
        }
        view.btnReadyLater.setOnClickListener { dismiss() }
        view.root.setOnClickListener { dismiss() }

        root.addView(view.root)
        binding = view
        blurController.setBlurred(this, true)

        view.root.alpha = 0f
        view.root.animate().alpha(1f).setDuration(FADE_MS).start()
        view.readyCard.scaleX = START_SCALE
        view.readyCard.scaleY = START_SCALE
        view.readyCard.animate().scaleX(1f).scaleY(1f).setDuration(SCALE_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED).start()
    }

    fun dismiss() {
        val view = binding ?: return
        binding = null
        blurController.setBlurred(this, false)
        view.root.isClickable = false
        view.root.animate().alpha(0f).setDuration(FADE_MS).withEndAction { root.removeView(view.root) }.start()
    }

    private companion object {
        const val FADE_MS = 180L
        const val SCALE_MS = 280L
        const val START_SCALE = 1.08f
        const val FLAT_BACKDROP_ALPHA = 0.9f
    }
}
