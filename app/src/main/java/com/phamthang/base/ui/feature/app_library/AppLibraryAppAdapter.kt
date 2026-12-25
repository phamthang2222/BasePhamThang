package com.phamthang.base.ui.feature.app_library

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.databinding.ItemAppLibraryAppBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.launcher.domain.model.app.LauncherApp

class AppLibraryAppAdapter(
    private val bindIcon: (ImageView, LauncherApp) -> Unit,
    private val onAppClick: (AppLibraryAppRow) -> Unit,
) : ListAdapter<AppLibraryAppRow, AppLibraryAppAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemAppLibraryAppBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    inner class Holder(
        private val binding: ItemAppLibraryAppBinding,
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: AppLibraryAppRow) {
            binding.tvAppName.text = row.app.label
            binding.tvCategory.text = row.customFolderName
                ?: binding.root.context.getString(row.categoryTitleRes)
            binding.divider.isVisible = row.showDivider
            bindIcon(binding.ivAppIcon, row.app)
            binding.root.tap { onAppClick(row) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<AppLibraryAppRow>() {
        override fun areItemsTheSame(oldItem: AppLibraryAppRow, newItem: AppLibraryAppRow): Boolean =
            oldItem.app.key == newItem.app.key

        override fun areContentsTheSame(oldItem: AppLibraryAppRow, newItem: AppLibraryAppRow): Boolean =
            oldItem == newItem
    }
}
