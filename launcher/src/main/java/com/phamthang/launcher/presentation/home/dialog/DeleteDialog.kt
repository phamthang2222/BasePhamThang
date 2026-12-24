package com.phamthang.launcher.presentation.home.dialog

import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.core.view.isVisible
import com.phamthang.launcher.databinding.ViewLauncherDeleteDialogBinding
import com.phamthang.launcher.presentation.motion.LauncherMotion

/** Hộp thoại "Delete …": gỡ khỏi màn hình chính, gỡ hẳn app, hoặc huỷ. Chạm ra ngoài thẻ cũng là huỷ. */
internal class DeleteDialog(private val root: FrameLayout) {

    private var binding: ViewLauncherDeleteDialogBinding? = null

    val isShowing: Boolean get() = binding != null

    /**
     * Hiện hộp thoại.
     *
     * @param onDeleteFromHome chạy khi bấm "Delete from Home screen"; null thì ẩn nút này.
     * @param onDeleteApp chạy khi bấm "Delete application"; null (chỉ xoá widget) thì ẩn nút này.
     */
    fun show(title: String, onDeleteFromHome: (() -> Unit)?, onDeleteApp: (() -> Unit)?) {
        if (isShowing) return
        val view = ViewLauncherDeleteDialogBinding.inflate(LayoutInflater.from(root.context), root, false)
        view.tvDeleteTitle.text = title
        // Câu giải thích nói về việc app vẫn còn trong Thư viện: chỉ đúng khi có đủ cả hai cách xoá.
        view.tvDeleteMessage.isVisible = onDeleteFromHome != null && onDeleteApp != null
        view.btnDeleteFromHome.isVisible = onDeleteFromHome != null
        view.btnDeleteApp.isVisible = onDeleteApp != null
        view.btnDeleteFromHome.setOnClickListener { dismissThen(onDeleteFromHome) }
        view.btnDeleteApp.setOnClickListener { dismissThen(onDeleteApp) }
        view.btnDeleteCancel.setOnClickListener { dismiss() }
        view.root.setOnClickListener { dismiss() }

        root.addView(view.root)
        binding = view

        view.root.alpha = 0f
        view.root.animate().alpha(1f).setDuration(FADE_MS).start()
        view.deleteCard.scaleX = START_SCALE
        view.deleteCard.scaleY = START_SCALE
        view.deleteCard.animate().scaleX(1f).scaleY(1f).setDuration(SCALE_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED).start()
    }

    /** Đóng hộp thoại, không xoá gì. */
    fun dismiss() {
        val view = binding ?: return
        binding = null
        view.root.isClickable = false
        view.root.animate().alpha(0f).setDuration(FADE_MS).withEndAction { root.removeView(view.root) }.start()
    }

    /** Đóng rồi chạy [action]; bấm lần nữa khi hộp thoại đang mờ dần thì bỏ qua. */
    private fun dismissThen(action: (() -> Unit)?) {
        if (!isShowing) return
        dismiss()
        action?.invoke()
    }

    private companion object {
        const val FADE_MS = 180L
        const val SCALE_MS = 280L
        const val START_SCALE = 1.08f
    }
}
