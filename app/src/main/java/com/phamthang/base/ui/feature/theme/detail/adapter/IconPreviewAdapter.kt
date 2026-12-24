package com.phamthang.base.ui.feature.theme.detail.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.databinding.ItemIconPreviewBinding
import com.phamthang.base.ui.feature.theme.loadThemeImage
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.domain.model.theme.ThemeItem

/** Một icon trong bộ, dùng cho lưới xem trước. */
data class IconPreviewItem(
    val slot: IconSlot,
    val url: String,
    val version: Int,
)

/** Các icon của theme theo thứ tự [IconSlot]; rỗng nếu theme không có bộ icon. */
fun ThemeItem.toIconPreviews(): List<IconPreviewItem> = IconSlot.entries.mapNotNull { slot ->
    iconPack?.icons?.get(slot)?.let { url -> IconPreviewItem(slot, url, version) }
}

/** 4-column RecyclerView adapter displaying all icons in a pack. */
class IconPreviewAdapter : ListAdapter<IconPreviewItem, IconPreviewAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemIconPreviewBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        private val binding: ItemIconPreviewBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: IconPreviewItem) {
            binding.tvLabel.text = item.slot.displayName
            binding.ivIcon.loadThemeImage(item.url, item.version)
        }
    }

    private companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<IconPreviewItem>() {
            override fun areItemsTheSame(oldItem: IconPreviewItem, newItem: IconPreviewItem): Boolean =
                oldItem.slot == newItem.slot

            override fun areContentsTheSame(oldItem: IconPreviewItem, newItem: IconPreviewItem): Boolean =
                oldItem == newItem
        }
    }
}
