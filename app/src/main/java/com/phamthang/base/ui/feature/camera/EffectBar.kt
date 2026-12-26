package com.phamthang.base.ui.feature.camera

import com.phamthang.base.R
import com.phamthang.base.databinding.ItemEffectSlotBinding
import com.phamthang.base.databinding.ViewEffectBarBinding
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectChoice
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.extention.tap

/** One slot per gesture, with the effect that it carries. A tap moves on to the next effect. */
class EffectBar(binding: ViewEffectBarBinding, onSlotClick: (HandGesture) -> Unit) {

    private val slots: Map<HandGesture, ItemEffectSlotBinding> = mapOf(
        HandGesture.ONE_FINGER to binding.slotOneFinger,
        HandGesture.TWO_FINGERS to binding.slotTwoFingers,
        HandGesture.OPEN_PALM to binding.slotOpenPalm,
        HandGesture.FIST to binding.slotFist
    )

    init {
        slots.forEach { (gesture, slot) ->
            slot.tvGesture.setText(gesture.symbol)
            slot.root.tap { onSlotClick(gesture) }
        }
    }

    fun showChoice(choice: EffectChoice) = slots.forEach { (gesture, slot) ->
        val effect = choice[gesture]
        val name = slot.root.context.getString(effect?.title ?: R.string.effect_off)
        slot.tvEffect.text = name
        slot.root.alpha = if (effect == null) OFF_ALPHA else 1f
        slot.root.contentDescription =
            slot.root.context.getString(R.string.effect_slot, slot.root.context.getString(gesture.title), name)
    }

    /** Lights up the slot of the gesture that the camera sees. */
    fun showGesture(gesture: HandGesture?) =
        slots.forEach { (slotGesture, slot) -> slot.root.isSelected = slotGesture == gesture }

    private val HandGesture.symbol: Int
        get() = when (this) {
            HandGesture.ONE_FINGER -> R.string.symbol_one_finger
            HandGesture.TWO_FINGERS -> R.string.symbol_two_fingers
            HandGesture.OPEN_PALM -> R.string.symbol_open_palm
            HandGesture.FIST -> R.string.symbol_fist
        }

    private val HandGesture.title: Int
        get() = when (this) {
            HandGesture.ONE_FINGER -> R.string.gesture_one_finger
            HandGesture.TWO_FINGERS -> R.string.gesture_two_fingers
            HandGesture.OPEN_PALM -> R.string.gesture_open_palm
            HandGesture.FIST -> R.string.gesture_fist
        }

    private val Effect.title: Int
        get() = when (this) {
            Effect.STAR_BRUSH -> R.string.effect_star_brush
            Effect.LIGHTNING -> R.string.effect_lightning
            Effect.MAGIC_CIRCLE -> R.string.effect_magic_circle
            Effect.ENERGY_ORB -> R.string.effect_energy_orb
        }

    private companion object {
        const val OFF_ALPHA = 0.5f
    }
}
