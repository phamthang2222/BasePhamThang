package com.phamthang.base.ui.feature.app_library

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemManageLibraryFolderBinding
import com.phamthang.base.common.extension.tap

class ManageLibraryFolderAdapter(
    private val onFolderClick: (ManageLibraryFolderRow) -> Unit,
) : ListAdapter<ManageLibraryFolderRow, ManageLibraryFolderAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemManageLibraryFolderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    inner class Holder(
        private val binding: ItemManageLibraryFolderBinding,
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: ManageLibraryFolderRow) {
            binding.ivFolderIcon.setImageResource(
                if (row.isCustom) R.drawable.ic_library_folder else R.drawable.ic_library_folder_all
            )
            binding.tvFolderName.text = row.customTitle
                ?: row.titleRes?.let { binding.root.context.getString(it) }
                ?: ""
            binding.tvAppCount.text = row.appCount.toString()
            binding.divider.isVisible = row.showDivider
            binding.root.tap { onFolderClick(row) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<ManageLibraryFolderRow>() {
        override fun areItemsTheSame(
            oldItem: ManageLibraryFolderRow,
            newItem: ManageLibraryFolderRow,
        ): Boolean = oldItem.folderRef == newItem.folderRef

        override fun areContentsTheSame(
            oldItem: ManageLibraryFolderRow,
            newItem: ManageLibraryFolderRow,
        ): Boolean = oldItem == newItem
    }
}
