package com.phamthang.base.ui.feature.dress_up.adapter

import android.graphics.Bitmap
import com.phamthang.base.base.BaseAdapter
import com.phamthang.base.databinding.ItemOutfitBinding
import com.phamthang.base.model.outfit.OutfitItem

data class OutfitItemUi(val item: OutfitItem, val thumbnail: Bitmap?, val worn: Boolean)

class OutfitItemAdapter(
    private val onClick: (OutfitItem) -> Unit
) : BaseAdapter<ItemOutfitBinding, OutfitItemUi>(
    { inflater, parent, attach -> ItemOutfitBinding.inflate(inflater, parent, attach) }
) {
    override fun areItemsTheSame(oldItem: OutfitItemUi, newItem: OutfitItemUi) =
        oldItem.item.skinName == newItem.item.skinName

    override fun areContentsTheSame(oldItem: OutfitItemUi, newItem: OutfitItemUi) =
        oldItem.worn == newItem.worn && oldItem.thumbnail === newItem.thumbnail

    override fun onItemClickListener(item: OutfitItemUi) = onClick(item.item)

    override fun onBindData(binding: ItemOutfitBinding, item: OutfitItemUi, position: Int) {
        binding.imgThumb.setImageBitmap(item.thumbnail)
        binding.root.isSelected = item.worn
        binding.tvName.text = item.item.skinName.substringAfter('/')
    }
}
