package com.phamthang.base.ui.feature.hidden_apps

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.databinding.ItemHiddenAppBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.launcher.domain.model.app.LauncherApp

/** Danh sách app đang ẩn: icon, tên và nút hiện lại. */
class HiddenAppsAdapter(
    private val bindIcon: (ImageView, LauncherApp) -> Unit,
    private val onUnhide: (LauncherApp) -> Unit
) : ListAdapter<LauncherApp, HiddenAppsAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemHiddenAppBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    inner class Holder(private val binding: ItemHiddenAppBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(app: LauncherApp) {
            binding.tvAppName.text = app.label
            bindIcon(binding.ivAppIcon, app)
            binding.btnUnhide.tap { onUnhide(app) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<LauncherApp>() {
        override fun areItemsTheSame(oldItem: LauncherApp, newItem: LauncherApp): Boolean = oldItem.key == newItem.key
        override fun areContentsTheSame(oldItem: LauncherApp, newItem: LauncherApp): Boolean = oldItem == newItem
    }
}
