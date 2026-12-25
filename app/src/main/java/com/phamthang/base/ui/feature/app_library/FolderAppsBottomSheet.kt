package com.phamthang.base.ui.feature.app_library

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.phamthang.base.R
import com.phamthang.base.databinding.BtsFolderAppsBinding
import com.phamthang.base.databinding.ItemFolderAppCheckBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.app.LauncherApp

class FolderAppsBottomSheet(
    private val context: Context,
    private val target: FolderTarget,
    private val apps: List<LauncherApp>,
    initialCheckedKeys: Set<String>,
    private val bindIcon: (ImageView, LauncherApp) -> Unit,
    private val onSave: (Set<String>) -> Unit,
    private val onRenameClick: (CustomLibraryFolder, onRenamed: (String) -> Unit) -> Unit,
    private val onDeleteClick: (CustomLibraryFolder, onDeleted: () -> Unit) -> Unit,
    private val onDismiss: () -> Unit = {},
) {

    private val checkedKeys = initialCheckedKeys.toMutableSet()

    fun show(): BottomSheetDialog {
        val dialog = BottomSheetDialog(context)
        val binding = BtsFolderAppsBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(binding.root)

        val customFolder = target.customFolder
        binding.tvFolderName.text = customFolder?.name
            ?: target.titleRes?.let { context.getString(it) }
            ?: ""

        binding.layoutCustomActions.isVisible = customFolder != null
        if (customFolder != null) {
            binding.btnRename.tap {
                onRenameClick(customFolder) { newName ->
                    binding.tvFolderName.text = newName
                }
            }
            binding.btnDelete.tap {
                onDeleteClick(customFolder) {
                    dialog.dismiss()
                }
            }
        }

        val lastIndex = apps.lastIndex
        binding.rvApps.adapter = FolderAppCheckAdapter(
            apps = apps,
            lastIndex = lastIndex,
            isChecked = { key -> key in checkedKeys },
            bindIcon = bindIcon,
            onToggle = { key ->
                if (!checkedKeys.add(key)) {
                    checkedKeys.remove(key)
                }
            },
        )

        binding.btnSave.tap {
            val result = checkedKeys.toSet()
            dialog.dismiss()
            onSave(result)
        }

        val maxHeight = (context.resources.displayMetrics.heightPixels * 0.82f).toInt()
        binding.root.layoutParams = binding.root.layoutParams?.apply {
            height = maxHeight
        } ?: ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxHeight)

        val basePadding = (16f * context.resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            view.updatePadding(bottom = basePadding + navBottom)
            insets
        }

        dialog.setOnShowListener {
            val sheet = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            sheet?.setBackgroundColor(Color.TRANSPARENT)
            sheet?.let {
                BottomSheetBehavior.from(it).apply {
                    skipCollapsed = true
                    state = BottomSheetBehavior.STATE_EXPANDED
                }
            }
        }
        dialog.setOnDismissListener { onDismiss() }
        dialog.show()
        return dialog
    }

    private class FolderAppCheckAdapter(
        private val apps: List<LauncherApp>,
        private val lastIndex: Int,
        private val isChecked: (String) -> Boolean,
        private val bindIcon: (ImageView, LauncherApp) -> Unit,
        private val onToggle: (String) -> Unit,
    ) : RecyclerView.Adapter<FolderAppCheckAdapter.Holder>() {

        override fun getItemCount(): Int = apps.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
            Holder(ItemFolderAppCheckBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(apps[position], position)

        inner class Holder(
            private val binding: ItemFolderAppCheckBinding,
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(app: LauncherApp, position: Int) {
                binding.tvAppName.text = app.label
                binding.divider.isVisible = position < lastIndex
                updateCheckIcon(isChecked(app.key))
                bindIcon(binding.ivAppIcon, app)
                binding.root.setOnClickListener {
                    onToggle(app.key)
                    updateCheckIcon(isChecked(app.key))
                }
            }

            private fun updateCheckIcon(checked: Boolean) {
                binding.ivCheck.setImageResource(
                    if (checked) R.drawable.ic_transition_radio_checked
                    else R.drawable.ic_transition_radio_unchecked
                )
            }
        }
    }
}
