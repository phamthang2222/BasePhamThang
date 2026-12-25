package com.phamthang.base.ui.feature.change_app_name

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.phamthang.base.R
import com.phamthang.base.databinding.DialogEditAppNameBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.CustomAppNameRepository

class EditAppNameDialog(
    private val context: Context,
    private val app: LauncherApp,
    private val onSave: (String) -> Unit,
    private val onDismiss: () -> Unit = {},
) {

    fun show(): Dialog {
        val dialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
        }
        val binding = DialogEditAppNameBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(binding.root)
        dialog.setCancelable(true)

        val scrimColor = ContextCompat.getColor(context, R.color.app_name_dialog_scrim)
        val dimFraction = Color.alpha(scrimColor) / 255f
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(dimFraction)
            setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            )
            decorView.setBackgroundColor(Color.TRANSPARENT)
        }

        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager

        fun applyValidation(rawText: CharSequence?) {
            val trimmed = rawText?.toString()?.trim().orEmpty()
            val isTooLong = trimmed.length > CustomAppNameRepository.MAX_NAME_LENGTH
            val isValid = trimmed.isNotEmpty() && !isTooLong

            binding.btnClear.isVisible = !rawText.isNullOrEmpty()
            binding.layoutInputBox.setBackgroundResource(
                if (isTooLong) R.drawable.bg_app_name_input_error else R.drawable.bg_app_name_input_focused
            )
            binding.tvInputLabel.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (isTooLong) R.color.app_name_error else R.color.theme_primary
                )
            )
            binding.tvError.isVisible = isTooLong
            binding.btnSave.isEnabled = isValid
            binding.btnSave.setBackgroundResource(
                if (isValid) R.drawable.bg_theme_primary_btn else R.drawable.bg_app_name_save_disabled
            )
            binding.btnSave.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (isValid) R.color.white else R.color.theme_text_secondary
                )
            )
        }

        fun submitIfValid(): Boolean {
            val trimmed = binding.etAppName.text?.toString()?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed.length > CustomAppNameRepository.MAX_NAME_LENGTH) {
                return false
            }
            dialog.dismiss()
            onSave(trimmed)
            return true
        }

        binding.etAppName.setText(app.label)
        binding.etAppName.setSelection(app.label.length)
        applyValidation(app.label)

        binding.etAppName.doAfterTextChanged { text ->
            applyValidation(text)
        }

        binding.etAppName.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitIfValid()
            } else {
                false
            }
        }

        binding.btnClear.setOnClickListener {
            binding.etAppName.text?.clear()
        }

        binding.btnCancel.tap { dialog.dismiss() }
        binding.btnSave.tap { submitIfValid() }

        dialog.setOnShowListener {
            binding.etAppName.requestFocus()
            binding.etAppName.post {
                imm?.showSoftInput(binding.etAppName, InputMethodManager.SHOW_IMPLICIT)
            }
        }

        dialog.setOnDismissListener {
            imm?.hideSoftInputFromWindow(binding.etAppName.windowToken, 0)
            onDismiss()
        }

        dialog.show()
        return dialog
    }
}
