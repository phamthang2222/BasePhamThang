package com.phamthang.base.ui.feature.theme.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemThemeChipBinding
import com.phamthang.base.extention.tap
import com.phamthang.launcher.theme.ThemeCategory

data class ThemeChipItem(
    val category: ThemeCategory,
    val isSelected: Boolean
)

class ThemeCategoryAdapter(
    private val onChipClick: (ThemeCategory) -> Unit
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
            binding.tvChip.setText(labelResFor(item.category))
            if (item.isSelected) {
                binding.tvChip.setBackgroundResource(R.drawable.bg_theme_chip_selected)
                binding.tvChip.setTextColor(ContextCompat.getColor(ctx, R.color.white))
                binding.tvChip.typeface = ResourcesCompat.getFont(ctx, R.font.inter_24pt_semibold)
            } else {
                binding.tvChip.setBackgroundResource(R.drawable.bg_theme_chip_unselected)
                binding.tvChip.setTextColor(ContextCompat.getColor(ctx, R.color.theme_text_primary))
                binding.tvChip.typeface = ResourcesCompat.getFont(ctx, R.font.inter_24pt_medium)
            }
            binding.root.tap { onChipClick(item.category) }
        }
    }

    @StringRes
    private fun labelResFor(category: ThemeCategory): Int = when (category) {
        ThemeCategory.ALL -> R.string.theme_cat_all
        ThemeCategory.ABSTRACT -> R.string.theme_cat_abstract
        ThemeCategory.NATURE -> R.string.theme_cat_nature
        ThemeCategory.MINIMAL -> R.string.theme_cat_minimal
        ThemeCategory.COLORFUL -> R.string.theme_cat_colorful
        ThemeCategory.PASTEL -> R.string.theme_cat_pastel
        ThemeCategory.DARK -> R.string.theme_cat_dark
        ThemeCategory.CLOCK -> R.string.theme_cat_clock
        ThemeCategory.WEATHER -> R.string.theme_cat_weather
        ThemeCategory.CALENDAR -> R.string.theme_cat_calendar
    }

    private object DiffCallback : DiffUtil.ItemCallback<ThemeChipItem>() {
        override fun areItemsTheSame(oldItem: ThemeChipItem, newItem: ThemeChipItem): Boolean {
            return oldItem.category == newItem.category
        }

        override fun areContentsTheSame(oldItem: ThemeChipItem, newItem: ThemeChipItem): Boolean {
            return oldItem == newItem
        }
    }
}
