package com.phamthang.base.ui.feature.dress_up.adapter

import com.phamthang.base.base.BaseAdapter
import com.phamthang.base.databinding.ItemOutfitCategoryBinding
import com.phamthang.base.model.outfit.DressUpCharacterSpec

data class CharacterUi(val spec: DressUpCharacterSpec, val selected: Boolean)

class CharacterAdapter(
    private val onClick: (DressUpCharacterSpec) -> Unit
) : BaseAdapter<ItemOutfitCategoryBinding, CharacterUi>(
    { inflater, parent, attach -> ItemOutfitCategoryBinding.inflate(inflater, parent, attach) }
) {
    override fun areItemsTheSame(oldItem: CharacterUi, newItem: CharacterUi) = oldItem.spec == newItem.spec

    override fun areContentsTheSame(oldItem: CharacterUi, newItem: CharacterUi) = oldItem == newItem

    override fun onItemClickListener(item: CharacterUi) = onClick(item.spec)

    override fun onBindData(binding: ItemOutfitCategoryBinding, item: CharacterUi, position: Int) {
        binding.tvCategory.setText(item.spec.titleRes)
        binding.tvCategory.isSelected = item.selected
    }
}
