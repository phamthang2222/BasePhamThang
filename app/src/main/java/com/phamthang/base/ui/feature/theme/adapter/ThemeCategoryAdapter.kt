package com.phamthang.base.ui.feature.theme.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemThemeChipBinding
import com.phamthang.base.common.extension.tap

/** Một ô lọc; [categoryId] null là ô "All". */
data class ThemeChipItem(
    val categoryId: String?,
    val label: String,
    val isSelected: Boolean
)

class ThemeCategoryAdapter(
    private val onChipClick: (categoryId: String?) -> Unit
) : ListAdapter<ThemeChipItem, ThemeCategoryAdapter.ChipViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChipViewHolder {
        val binding = ItemThemeChipBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ChipViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ChipViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ChipViewHolder(
        private val binding: ItemThemeChipBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ThemeChipItem) {
            val ctx = binding.root.context
            binding.tvChip.text = item.label
            if (item.isSelected) {
                binding.tvChip.setBackgroundResource(R.drawable.bg_theme_chip_selected)
                binding.tvChip.setTextColor(ContextCompat.getColor(ctx, R.color.white))
                binding.tvChip.typeface = ResourcesCompat.getFont(ctx, R.font.inter_24pt_semibold)
            } else {
                binding.tvChip.setBackgroundResource(R.drawable.bg_theme_chip_unselected)
                binding.tvChip.setTextColor(ContextCompat.getColor(ctx, R.color.theme_text_primary))
                binding.tvChip.typeface = ResourcesCompat.getFont(ctx, R.font.inter_24pt_medium)
            }
            binding.root.tap { onChipClick(item.categoryId) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ThemeChipItem>() {
        override fun areItemsTheSame(oldItem: ThemeChipItem, newItem: ThemeChipItem): Boolean {
            return oldItem.categoryId == newItem.categoryId
        }

        override fun areContentsTheSame(oldItem: ThemeChipItem, newItem: ThemeChipItem): Boolean {
            return oldItem == newItem
        }
    }
}
