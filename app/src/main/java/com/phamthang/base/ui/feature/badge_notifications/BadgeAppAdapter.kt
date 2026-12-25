package com.phamthang.base.ui.feature.badge_notifications

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.databinding.ItemBadgeAppBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.launcher.domain.model.app.LauncherApp

data class BadgeAppRow(
    val app: LauncherApp,
    val showDivider: Boolean,
)

class BadgeAppAdapter(
    private val bindIcon: (ImageView, LauncherApp) -> Unit,
    private val onAppClick: (LauncherApp) -> Unit,
) : ListAdapter<BadgeAppRow, BadgeAppAdapter.Holder>(Diff) {

    fun submitApps(apps: List<LauncherApp>) {
        val lastIndex = apps.lastIndex
        submitList(
            apps.mapIndexed { index, app ->
                BadgeAppRow(app = app, showDivider = index < lastIndex)
            }
        )
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemBadgeAppBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    inner class Holder(
        private val binding: ItemBadgeAppBinding,
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: BadgeAppRow) {
            binding.tvAppName.text = row.app.label
            binding.divider.isVisible = row.showDivider
            bindIcon(binding.ivAppIcon, row.app)
            binding.root.tap { onAppClick(row.app) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<BadgeAppRow>() {
        override fun areItemsTheSame(oldItem: BadgeAppRow, newItem: BadgeAppRow): Boolean =
            oldItem.app.key == newItem.app.key

        override fun areContentsTheSame(oldItem: BadgeAppRow, newItem: BadgeAppRow): Boolean =
            oldItem == newItem
    }
}
