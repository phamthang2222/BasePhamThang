package com.phamthang.base.ui.feature.camera

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemEffectBinding
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.extention.tap

data class EffectItem(val effect: Effect, val isChosen: Boolean)

/** The list of effects to choose from. */
class EffectAdapter(
    private val onClick: (Effect) -> Unit
) : ListAdapter<EffectItem, EffectAdapter.EffectHolder>(ItemDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        EffectHolder(ItemEffectBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: EffectHolder, position: Int) = holder.bind(getItem(position))

    inner class EffectHolder(private val binding: ItemEffectBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: EffectItem) {
            binding.root.isSelected = item.isChosen
            binding.imgEffect.setImageResource(item.effect.image)
            binding.tvEffect.setText(item.effect.title)
            binding.root.tap { onClick(item.effect) }
        }
    }

    private object ItemDiff : DiffUtil.ItemCallback<EffectItem>() {
        override fun areItemsTheSame(oldItem: EffectItem, newItem: EffectItem) = oldItem.effect == newItem.effect
        override fun areContentsTheSame(oldItem: EffectItem, newItem: EffectItem) = oldItem == newItem

        // Any payload will do: it keeps the item from blinking when only the choice changes.
        override fun getChangePayload(oldItem: EffectItem, newItem: EffectItem) = Unit
    }
}

private val Effect.title: Int
    get() = when (this) {
        Effect.LIGHTNING -> R.string.effect_lightning
        Effect.ENERGY -> R.string.effect_energy
        Effect.STARS -> R.string.effect_stars
        Effect.MAGIC_CIRCLE -> R.string.effect_magic_circle
        Effect.FIRE -> R.string.effect_fire
        Effect.ICE -> R.string.effect_ice
        Effect.MUSIC -> R.string.effect_music
        Effect.SWORDS -> R.string.effect_swords
        Effect.WATER -> R.string.effect_water
        Effect.DRAGON -> R.string.effect_dragon
    }

private val Effect.image: Int
    get() = when (this) {
        Effect.LIGHTNING -> R.drawable.img_effect_lightning
        Effect.ENERGY -> R.drawable.img_effect_energy
        Effect.STARS -> R.drawable.img_effect_stars
        Effect.MAGIC_CIRCLE -> R.drawable.img_effect_magic_circle
        Effect.FIRE -> R.drawable.img_effect_fire
        Effect.ICE -> R.drawable.img_effect_ice
        Effect.MUSIC -> R.drawable.img_effect_music
        Effect.SWORDS -> R.drawable.img_effect_swords
        Effect.WATER -> R.drawable.img_effect_water
        Effect.DRAGON -> R.drawable.img_effect_dragon
    }
