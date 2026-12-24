package com.phamthang.base.ui.feature.theme.dialog

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.phamthang.base.R
import com.phamthang.base.databinding.DialogThemeApplyingBinding

/**
 * Hộp thoại "Applying" trong lúc tải ảnh theme và áp dụng. Chạm ra ngoài không đóng;
 * nút Back gọi [onCancel] để dừng tải. Tự đóng khi [activity] bị huỷ.
 */
class ThemeApplyingDialog(
    private val activity: ComponentActivity,
    private val onCancel: () -> Unit,
) : DefaultLifecycleObserver {

    private var dialog: Dialog? = null
    private var binding: DialogThemeApplyingBinding? = null

    init {
        activity.lifecycle.addObserver(this)
    }

    /** [progress] là phần trăm đã tải; null là không áp dụng gì nên đóng hộp thoại. */
    fun render(progress: Int?) {
        if (progress == null) {
            dismiss()
            return
        }
        val views = binding ?: open()
        views.progressApplying.setProgressCompat(progress, true)
        views.tvApplyingPercent.text = activity.getString(R.string.theme_applying_percent, progress)
    }

    private fun open(): DialogThemeApplyingBinding {
        val views = DialogThemeApplyingBinding.inflate(LayoutInflater.from(activity))
        val scrimColor = ContextCompat.getColor(activity, R.color.theme_scrim)
        dialog = Dialog(activity).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(views.root)
            setCanceledOnTouchOutside(false)
            setOnCancelListener { onCancel() }
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(Color.alpha(scrimColor) / MAX_ALPHA)
            }
            show()
        }
        binding = views
        return views
    }

    private fun dismiss() {
        dialog?.dismiss()
        dialog = null
        binding = null
    }

    override fun onDestroy(owner: LifecycleOwner) = dismiss()

    private companion object {
        const val MAX_ALPHA = 255f
    }
}
