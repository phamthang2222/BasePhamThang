package com.phamthang.base.ui.feature.dress_up.adapter

import com.phamthang.base.base.BaseAdapter
import com.phamthang.base.databinding.ItemOutfitCategoryBinding
import com.phamthang.base.model.outfit.OutfitCategory

data class OutfitCategoryUi(val category: OutfitCategory, val selected: Boolean)

class OutfitCategoryAdapter(
    private val onClick: (OutfitCategory) -> Unit
) : BaseAdapter<ItemOutfitCategoryBinding, OutfitCategoryUi>(
    { inflater, parent, attach -> ItemOutfitCategoryBinding.inflate(inflater, parent, attach) }
) {
    override fun areItemsTheSame(oldItem: OutfitCategoryUi, newItem: OutfitCategoryUi) =
        oldItem.category == newItem.category

    override fun areContentsTheSame(oldItem: OutfitCategoryUi, newItem: OutfitCategoryUi) =
        oldItem == newItem

    override fun onItemClickListener(item: OutfitCategoryUi) = onClick(item.category)

    override fun onBindData(binding: ItemOutfitCategoryBinding, item: OutfitCategoryUi, position: Int) {
        binding.tvCategory.setText(item.category.titleRes)
        binding.tvCategory.isSelected = item.selected
    }
}
