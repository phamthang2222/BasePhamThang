package com.phamthang.base.ui.feature.app_library

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.phamthang.base.R
import com.phamthang.base.databinding.DialogResetLibraryBinding
import com.phamthang.base.common.extension.tap

class ResetLibraryDialog(
    private val context: Context,
    @StringRes private val titleRes: Int = R.string.app_library_reset_dialog_title,
    @StringRes private val messageRes: Int = R.string.app_library_reset_dialog_message,
    @StringRes private val confirmRes: Int = R.string.app_library_reset,
    private val onConfirm: () -> Unit,
    private val onDismiss: () -> Unit = {},
) {

    fun show(): Dialog {
        val dialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
        }
        val binding = DialogResetLibraryBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(binding.root)
        dialog.setCancelable(true)

        binding.tvDialogTitle.setText(titleRes)
        binding.tvDialogMessage.setText(messageRes)
        binding.btnReset.setText(confirmRes)

        val scrimColor = ContextCompat.getColor(context, R.color.theme_scrim)
        val dimFraction = Color.alpha(scrimColor) / 255f
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(dimFraction)
            decorView.setBackgroundColor(Color.TRANSPARENT)
        }

        binding.btnCancel.tap { dialog.dismiss() }
        binding.btnReset.tap {
            dialog.dismiss()
            onConfirm()
        }

        dialog.setOnDismissListener { onDismiss() }
        dialog.show()
        return dialog
    }
}
