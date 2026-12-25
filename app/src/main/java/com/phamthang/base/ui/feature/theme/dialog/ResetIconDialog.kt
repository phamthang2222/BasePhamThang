package com.phamthang.base.ui.feature.theme.dialog

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import androidx.core.content.ContextCompat
import com.phamthang.base.R
import com.phamthang.base.databinding.DialogResetIconBinding
import com.phamthang.base.common.extension.tap

/** Confirmation dialog for resetting all app icons back to defaults. */
class ResetIconDialog(
    private val context: Context,
    private val onConfirmReset: () -> Unit
) {

    fun show() {
        val dialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
        }
        val binding = DialogResetIconBinding.inflate(LayoutInflater.from(context))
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
        dialog.show()
    }
}
