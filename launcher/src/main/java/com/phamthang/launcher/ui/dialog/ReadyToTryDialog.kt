package com.phamthang.launcher.ui.dialog

import android.view.LayoutInflater
import android.widget.FrameLayout
import com.phamthang.launcher.databinding.ViewLauncherReadyDialogBinding
import com.phamthang.launcher.ui.motion.LauncherMotion

/**
 * Hộp thoại "Ready to try it out?" (Figma 30014:33070): hiện khi app chưa là Màn hình chính mặc định.
 * Thẻ trắng trên lớp tối, màn Home phía sau vẫn rõ nét.
 * "Set as Default" mở hộp thoại hệ thống, "Later" chỉ đóng lần này.
 */
class ReadyToTryDialog(
    private val root: FrameLayout,
//    private val blurController: HomeBlurController,
) {
    private var binding: ViewLauncherReadyDialogBinding? = null

    val isShowing: Boolean get() = binding != null

    /** Hiện hộp thoại; [onSetDefault] chạy khi bấm "Set as Default". */
    fun show(onSetDefault: () -> Unit) {
        if (isShowing) return
        val context = root.context
        val view = ViewLauncherReadyDialogBinding.inflate(LayoutInflater.from(context), root, false)
        view.ivReadyIcon.setImageDrawable(context.applicationInfo.loadIcon(context.packageManager))
        view.btnReadySetDefault.setOnClickListener {
            dismiss()
            onSetDefault()
        }
        view.btnReadyLater.setOnClickListener { dismiss() }
        view.root.setOnClickListener { dismiss() }

        root.addView(view.root)
        binding = view

        view.root.alpha = 0f
        view.root.animate().alpha(1f).setDuration(FADE_MS).start()
        view.readyCard.scaleX = START_SCALE
        view.readyCard.scaleY = START_SCALE
        view.readyCard.animate().scaleX(1f).scaleY(1f).setDuration(SCALE_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED).start()
    }

    /** Đóng hộp thoại. */
    fun dismiss() {
        val view = binding ?: return
        binding = null
        view.root.isClickable = false
        view.root.animate().alpha(0f).setDuration(FADE_MS).withEndAction { root.removeView(view.root) }.start()
    }

    private companion object {
        const val FADE_MS = 180L
        const val SCALE_MS = 280L
        const val START_SCALE = 1.08f
    }
}
