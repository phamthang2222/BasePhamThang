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
            }
        )
        binding.tvArrowCount.text = ctx.getString(R.string.level_arrows_count, item.arrowCount)
    }
}
