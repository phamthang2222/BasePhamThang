package com.phamthang.base.ui.feature.home.fragment_settings.adapter

import android.graphics.Color
import com.phamthang.base.R
import com.phamthang.base.base.BaseAdapter
import com.phamthang.base.databinding.ItemExitEffectBinding
import com.phamthang.base.model.game.ExitEffectTheme

class ExitEffectAdapter(
    initialTheme: ExitEffectTheme?,
    private val onThemeSelected: (ExitEffectTheme) -> Unit
) : BaseAdapter<ItemExitEffectBinding, ExitEffectTheme>(ItemExitEffectBinding::inflate) {

    var selectedTheme: ExitEffectTheme? = initialTheme
        private set

    fun selectTheme(theme: ExitEffectTheme?) {
        if (selectedTheme == theme) return
        val oldIndex = selectedTheme?.let { listData.indexOf(it) } ?: -1
        val newIndex = theme?.let { listData.indexOf(it) } ?: -1
        selectedTheme = theme
        if (oldIndex >= 0) notifyItemChanged(oldIndex)
        if (newIndex >= 0) notifyItemChanged(newIndex)
    }

    override fun areItemsTheSame(oldItem: ExitEffectTheme, newItem: ExitEffectTheme): Boolean {
        return oldItem == newItem
    }

    override fun areContentsTheSame(oldItem: ExitEffectTheme, newItem: ExitEffectTheme): Boolean {
        return oldItem == newItem
    }

    override fun onItemClickListener(item: ExitEffectTheme) {
        selectTheme(item)
        onThemeSelected(item)
    }

    override fun onBindData(binding: ItemExitEffectBinding, item: ExitEffectTheme, position: Int) {
        val isSelected = item == selectedTheme
        if (item.isSuper) {
            binding.rootEffectItem.setBackgroundResource(
                if (isSelected) R.drawable.bg_super_effect_selected else R.drawable.bg_super_effect_unselected
            )
            binding.tvEffectName.setTextColor(
                Color.parseColor(if (isSelected) "#FFD700" else "#FFE082")
            )
        } else {
            binding.rootEffectItem.setBackgroundResource(
                if (isSelected) R.drawable.bg_style_item_selected else R.drawable.bg_style_item_unselected
            )
            binding.tvEffectName.setTextColor(Color.WHITE)
        }
        binding.tvEffectIcon.text = item.iconEmoji
        binding.tvEffectName.text = item.displayName
    }
}
