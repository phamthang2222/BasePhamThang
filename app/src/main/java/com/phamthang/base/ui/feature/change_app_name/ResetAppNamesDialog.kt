package com.phamthang.base.ui.feature.change_app_name

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import androidx.core.content.ContextCompat
import com.phamthang.base.R
import com.phamthang.base.databinding.DialogResetAppNamesBinding
import com.phamthang.base.common.extension.tap

class ResetAppNamesDialog(
    private val context: Context,
    private val onConfirmReset: () -> Unit,
    private val onDismiss: () -> Unit = {},
) {

    fun show(): Dialog {
        val dialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
        }
        val binding = DialogResetAppNamesBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(binding.root)
        dialog.setCancelable(true)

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
            onConfirmReset()
        }

        dialog.setOnDismissListener { onDismiss() }
        dialog.show()
        return dialog
    }
}
