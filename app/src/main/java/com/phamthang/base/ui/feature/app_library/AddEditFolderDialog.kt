package com.phamthang.base.ui.feature.app_library

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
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
import com.phamthang.base.databinding.DialogAddFolderBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.library.FolderNameValidation
import com.phamthang.launcher.domain.model.library.MAX_FOLDER_NAME_LENGTH

class AddEditFolderDialog(
    private val context: Context,
    private val existingFolders: List<CustomLibraryFolder>,
    private val reservedNames: Set<String>,
    private val editingFolder: CustomLibraryFolder? = null,
    private val onSave: (String) -> Unit,
    private val onDismiss: () -> Unit = {},
) {

    fun show(): Dialog {
        val dialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
        }
        val binding = DialogAddFolderBinding.inflate(LayoutInflater.from(context))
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
        val normalInputBg = createNormalInputBackground()

        binding.tvDialogTitle.setText(
            if (editingFolder == null) R.string.app_library_add_folder
            else R.string.app_library_edit_folder
        )

        fun applyValidation(rawText: CharSequence?) {
            val raw = rawText?.toString().orEmpty()
            val trimmed = raw.trim()
            binding.btnClear.isVisible = raw.isNotEmpty()

            when {
                trimmed.isEmpty() -> {
                    binding.layoutInputBox.background = normalInputBg
                    binding.tvInputLabel.setTextColor(
                        ContextCompat.getColor(context, R.color.theme_text_secondary)
                    )
                    binding.tvError.isVisible = false
                    setSaveEnabled(binding, false)
                }

                trimmed.length > MAX_FOLDER_NAME_LENGTH -> {
                    binding.layoutInputBox.setBackgroundResource(R.drawable.bg_app_name_input_error)
                    binding.tvInputLabel.setTextColor(
                        ContextCompat.getColor(context, R.color.app_name_error)
                    )
                    binding.tvError.setText(R.string.app_library_error_too_long)
                    binding.tvError.isVisible = true
                    setSaveEnabled(binding, false)
                }

                FolderNameValidation.validate(
                    rawName = trimmed,
                    existingFolders = existingFolders,
                    reservedNames = reservedNames,
                    excludingFolderId = editingFolder?.id,
                ).isFailure -> {
                    binding.layoutInputBox.setBackgroundResource(R.drawable.bg_app_name_input_error)
                    binding.tvInputLabel.setTextColor(
                        ContextCompat.getColor(context, R.color.app_name_error)
                    )
                    binding.tvError.setText(R.string.app_library_error_duplicate)
                    binding.tvError.isVisible = true
                    setSaveEnabled(binding, false)
                }

                else -> {
                    binding.layoutInputBox.setBackgroundResource(R.drawable.bg_app_name_input_focused)
                    binding.tvInputLabel.setTextColor(
                        ContextCompat.getColor(context, R.color.theme_primary)
                    )
                    binding.tvError.isVisible = false
                    setSaveEnabled(binding, true)
                }
            }
        }

        fun submitIfValid(): Boolean {
            val trimmed = binding.etFolderName.text?.toString()?.trim().orEmpty()
            val valid = FolderNameValidation.validate(
                rawName = trimmed,
                existingFolders = existingFolders,
                reservedNames = reservedNames,
                excludingFolderId = editingFolder?.id,
            ).getOrNull() ?: return false
            dialog.dismiss()
            onSave(valid)
            return true
        }

        val initialText = editingFolder?.name.orEmpty()
        binding.etFolderName.setText(initialText)
        binding.etFolderName.setSelection(initialText.length)
        applyValidation(initialText)

        binding.etFolderName.doAfterTextChanged { text ->
            applyValidation(text)
        }

        binding.etFolderName.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitIfValid()
            } else {
                false
            }
        }

        binding.btnClear.setOnClickListener {
            binding.etFolderName.text?.clear()
        }

        binding.btnCancel.tap { dialog.dismiss() }
        binding.btnSave.tap { submitIfValid() }

        dialog.setOnShowListener {
            binding.etFolderName.requestFocus()
            binding.etFolderName.post {
                imm?.showSoftInput(binding.etFolderName, InputMethodManager.SHOW_IMPLICIT)
            }
        }

        dialog.setOnDismissListener {
            imm?.hideSoftInputFromWindow(binding.etFolderName.windowToken, 0)
            onDismiss()
        }

        dialog.show()
        return dialog
    }

    private fun setSaveEnabled(binding: DialogAddFolderBinding, enabled: Boolean) {
        binding.btnSave.isEnabled = enabled
        binding.btnSave.setBackgroundResource(
            if (enabled) R.drawable.bg_theme_primary_btn else R.drawable.bg_app_name_save_disabled
        )
        binding.btnSave.setTextColor(
            ContextCompat.getColor(
                context,
                if (enabled) R.color.white else R.color.theme_text_secondary,
            )
        )
    }

    private fun createNormalInputBackground(): GradientDrawable {
        val density = context.resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(ContextCompat.getColor(context, R.color.white))
            cornerRadius = 12f * density
            setStroke(
                (1.5f * density).toInt().coerceAtLeast(1),
                ContextCompat.getColor(context, R.color.color_D6D6D6),
            )
        }
    }
}
