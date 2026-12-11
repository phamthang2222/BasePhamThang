package com.phamthang.base.ui.feature.home.framgent_home.adapter

import com.phamthang.base.R
import com.phamthang.base.base.BaseAdapter
import com.phamthang.base.databinding.ItemLevelBinding
import com.phamthang.base.ui.feature.game.model.LevelDifficulty
import com.phamthang.base.ui.feature.game.model.LevelItem

class LevelAdapter(
    private val onLevelClick: (LevelItem) -> Unit
) : BaseAdapter<ItemLevelBinding, LevelItem>(ItemLevelBinding::inflate) {

    override fun areItemsTheSame(oldItem: LevelItem, newItem: LevelItem): Boolean {
        return oldItem.levelNumber == newItem.levelNumber
    }

    override fun areContentsTheSame(oldItem: LevelItem, newItem: LevelItem): Boolean {
        return oldItem == newItem
    }

    override fun onItemClickListener(item: LevelItem) {
        onLevelClick(item)
    }

    override fun onBindData(binding: ItemLevelBinding, item: LevelItem, position: Int) {
        val ctx = binding.root.context
        binding.tvLevelNumber.text = ctx.getString(R.string.level_number_short, item.levelNumber)
        binding.tvDifficulty.text = item.difficulty.displayName
        binding.tvDifficulty.setBackgroundResource(
            when (item.difficulty) {
                LevelDifficulty.EASY -> R.drawable.bg_badge_easy
                LevelDifficulty.MEDIUM -> R.drawable.bg_badge_medium
                LevelDifficulty.HARD -> R.drawable.bg_badge_hard
                LevelDifficulty.SUPER_HARD -> R.drawable.bg_badge_super_hard
                LevelDifficulty.HELL -> R.drawable.bg_badge_hell
                LevelDifficulty.IMPOSSIBLE -> R.drawable.bg_badge_impossible
            }
        )
        binding.tvArrowCount.text = if (item.customName != null) {
            ctx.getString(R.string.level_special_subtitle, item.customName, item.arrowCount)
        } else {
            ctx.getString(R.string.level_arrows_count, item.arrowCount)
        }
    }
}
