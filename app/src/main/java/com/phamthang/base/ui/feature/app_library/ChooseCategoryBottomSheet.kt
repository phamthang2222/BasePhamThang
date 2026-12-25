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
import com.phamthang.base.databinding.BtsChooseCategoryBinding
import com.phamthang.base.databinding.ItemChooseCategoryBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.launcher.domain.model.library.BUILT_IN_FOLDER_CATEGORIES
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.library.customFolderRef
import com.phamthang.launcher.domain.model.app.LauncherApp

class ChooseCategoryBottomSheet(
    private val context: Context,
    private val row: AppLibraryAppRow,
    private val customFolders: List<CustomLibraryFolder>,
    private val bindIcon: (ImageView, LauncherApp) -> Unit,
    private val onSelect: (String?) -> Unit,
    private val onDismiss: () -> Unit = {},
) {

    fun show(): BottomSheetDialog {
        val dialog = BottomSheetDialog(context)
        val binding = BtsChooseCategoryBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(binding.root)

        val options = buildOptions()
        binding.tvAppName.text = row.app.label
        bindIcon(binding.ivAppIcon, row.app)

        binding.rvCategories.adapter = CategoryOptionAdapter(options) { selectedRef ->
            dialog.dismiss()
            onSelect(selectedRef)
        }

        val maxHeight = (context.resources.displayMetrics.heightPixels * 0.78f).toInt()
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

    private fun buildOptions(): List<CategoryOption> {
        val raw = mutableListOf<CategoryOption>()
        raw += CategoryOption(
            folderRef = null,
            customTitle = null,
            titleRes = R.string.app_library_default_category,
            subtitleRes = row.defaultCategory.appTitleRes,
            isSelected = row.activeFolderRef == null,
            showDivider = true,
        )
        customFolders.forEach { folder ->
            val ref = customFolderRef(folder.id)
            raw += CategoryOption(
                folderRef = ref,
                customTitle = folder.name,
                titleRes = R.string.app_library_default_category,
                subtitleRes = null,
                isSelected = row.activeFolderRef == ref,
                showDivider = true,
            )
        }
        BUILT_IN_FOLDER_CATEGORIES.forEach { category ->
            raw += CategoryOption(
                folderRef = category.name,
                customTitle = null,
                titleRes = category.appTitleRes,
                subtitleRes = null,
                isSelected = row.activeFolderRef == category.name,
                showDivider = true,
            )
        }
        val lastIndex = raw.lastIndex
        return raw.mapIndexed { index, option ->
            option.copy(showDivider = index < lastIndex)
        }
    }

    private class CategoryOptionAdapter(
        private val items: List<CategoryOption>,
        private val onClick: (String?) -> Unit,
    ) : RecyclerView.Adapter<CategoryOptionAdapter.Holder>() {

        override fun getItemCount(): Int = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
            Holder(ItemChooseCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

        inner class Holder(
            private val binding: ItemChooseCategoryBinding,
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(option: CategoryOption) {
                binding.tvCategoryName.text = option.customTitle
                    ?: binding.root.context.getString(option.titleRes)
                val subtitleRes = option.subtitleRes
                binding.tvSubtitle.isVisible = subtitleRes != null
                if (subtitleRes != null) {
                    binding.tvSubtitle.setText(subtitleRes)
                }
                binding.ivCheck.isVisible = option.isSelected
                binding.divider.isVisible = option.showDivider
                binding.root.tap { onClick(option.folderRef) }
            }
        }
    }
}
