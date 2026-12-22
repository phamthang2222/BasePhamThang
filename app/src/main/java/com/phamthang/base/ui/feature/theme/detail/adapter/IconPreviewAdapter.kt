package com.phamthang.base.ui.feature.theme.detail.adapter

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.phamthang.base.databinding.ItemIconPreviewBinding
import com.phamthang.launcher.theme.IconSlot

/** Represents a single icon slot and its asset path for preview grids. */
data class IconPreviewItem(
    val slot: IconSlot,
    val assetPath: String,
)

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
            Glide.with(binding.ivIcon)
                .load(Uri.parse("file:///android_asset/${item.assetPath}"))
                .into(binding.ivIcon)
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
