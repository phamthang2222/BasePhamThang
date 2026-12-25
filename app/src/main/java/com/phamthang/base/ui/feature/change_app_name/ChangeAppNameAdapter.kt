package com.phamthang.base.ui.feature.change_app_name

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.databinding.ItemChangeAppNameBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.launcher.domain.model.app.LauncherApp

data class ChangeAppNameRow(
    val app: LauncherApp,
    val showDivider: Boolean,
)

class ChangeAppNameAdapter(
    private val bindIcon: (ImageView, LauncherApp) -> Unit,
    private val onAppClick: (LauncherApp) -> Unit,
) : ListAdapter<ChangeAppNameRow, ChangeAppNameAdapter.Holder>(Diff) {

    fun submitApps(apps: List<LauncherApp>) {
        val lastIndex = apps.lastIndex
        submitList(
            apps.mapIndexed { index, app ->
                ChangeAppNameRow(app = app, showDivider = index < lastIndex)
            }
        )
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemChangeAppNameBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    inner class Holder(
        private val binding: ItemChangeAppNameBinding,
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: ChangeAppNameRow) {
            binding.tvAppName.text = row.app.label
            binding.divider.isVisible = row.showDivider
            bindIcon(binding.ivAppIcon, row.app)
            binding.root.tap { onAppClick(row.app) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<ChangeAppNameRow>() {
        override fun areItemsTheSame(oldItem: ChangeAppNameRow, newItem: ChangeAppNameRow): Boolean =
            oldItem.app.key == newItem.app.key

        override fun areContentsTheSame(oldItem: ChangeAppNameRow, newItem: ChangeAppNameRow): Boolean =
            oldItem == newItem
    }
}
