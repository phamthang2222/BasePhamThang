package com.phamthang.base.ui.feature.change_app_icon

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.databinding.ItemChangeAppIconBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.launcher.domain.model.app.LauncherApp

data class ChangeAppIconRow(val app: LauncherApp, val showDivider: Boolean)

/** Danh sách app ở bước 1 của luồng đổi icon; dòng cuối không có gạch ngăn. */
class ChangeAppIconAdapter(
    private val bindIcon: (ImageView, LauncherApp) -> Unit,
    private val onAppClick: (LauncherApp) -> Unit,
) : ListAdapter<ChangeAppIconRow, ChangeAppIconAdapter.Holder>(Diff) {

    fun submitApps(apps: List<LauncherApp>) {
        submitList(apps.mapIndexed { index, app -> ChangeAppIconRow(app, showDivider = index < apps.lastIndex) })
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemChangeAppIconBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    inner class Holder(private val binding: ItemChangeAppIconBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: ChangeAppIconRow) {
            binding.tvAppName.text = row.app.label
            binding.divider.isVisible = row.showDivider
            bindIcon(binding.ivAppIcon, row.app)
            binding.root.tap { onAppClick(row.app) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<ChangeAppIconRow>() {
        override fun areItemsTheSame(oldItem: ChangeAppIconRow, newItem: ChangeAppIconRow): Boolean =
            oldItem.app.key == newItem.app.key

        override fun areContentsTheSame(oldItem: ChangeAppIconRow, newItem: ChangeAppIconRow): Boolean =
            oldItem == newItem
    }
}
