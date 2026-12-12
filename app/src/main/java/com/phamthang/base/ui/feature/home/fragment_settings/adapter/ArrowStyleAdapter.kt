package com.phamthang.base.ui.feature.home.fragment_settings.adapter

import android.content.res.ColorStateList
import android.graphics.Color
import com.phamthang.base.R
import com.phamthang.base.base.BaseAdapter
import com.phamthang.base.databinding.ItemArrowStyleBinding
import com.phamthang.base.model.game.ArrowStyle

class ArrowStyleAdapter(
    initialStyle: ArrowStyle,
    private val onStyleSelected: (ArrowStyle) -> Unit
) : BaseAdapter<ItemArrowStyleBinding, ArrowStyle>(ItemArrowStyleBinding::inflate) {

    var selectedStyle: ArrowStyle = initialStyle
        private set

    fun selectStyle(style: ArrowStyle) {
        if (selectedStyle == style) return
        val oldIndex = listData.indexOf(selectedStyle)
        val newIndex = listData.indexOf(style)
        selectedStyle = style
        if (oldIndex >= 0) notifyItemChanged(oldIndex)
        if (newIndex >= 0) notifyItemChanged(newIndex)
    }

    override fun areItemsTheSame(oldItem: ArrowStyle, newItem: ArrowStyle): Boolean {
        return oldItem == newItem
    }

    override fun areContentsTheSame(oldItem: ArrowStyle, newItem: ArrowStyle): Boolean {
        return oldItem == newItem
    }

    override fun onItemClickListener(item: ArrowStyle) {
        selectStyle(item)
        onStyleSelected(item)
    }

    override fun onBindData(binding: ItemArrowStyleBinding, item: ArrowStyle, position: Int) {
        val isSelected = item == selectedStyle
        binding.rootStyleItem.setBackgroundResource(
            if (isSelected) R.drawable.bg_style_item_selected else R.drawable.bg_style_item_unselected
        )
        binding.vDotPrimary.backgroundTintList = ColorStateList.valueOf(parseSafeColor(item.previewPrimaryHex))
        binding.vDotSecondary.backgroundTintList = ColorStateList.valueOf(parseSafeColor(item.previewSecondaryHex))
        binding.tvStyleName.text = item.displayName
    }

    private fun parseSafeColor(hex: String): Int {
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            Color.CYAN
        }
    }
}
