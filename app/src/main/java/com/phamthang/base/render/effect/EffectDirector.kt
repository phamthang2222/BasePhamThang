package com.phamthang.base.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectChoice
import com.phamthang.base.domain.hand.HandPose

/** Gives the hand to the effect that is chosen for its gesture, and lets the others fade out. */
class EffectDirector(private val effects: Map<Effect, HandEffect>) {

    fun update(
        time: Float,
        step: Float,
        pose: HandPose?,
        choice: EffectChoice,
        space: ViewSpace,
        lights: LightBatch
    ) {
        val hand = pose?.let { HandInSpace(it, space) }
        val chosen = pose?.let { choice[it.gesture] }
        val finishing = effects.values.firstOrNull { it.isFinishing }
        for ((id, effect) in effects) {
            val isOnStage = id == chosen && (finishing == null || finishing === effect)
            effect.update(EffectFrame(time, step, hand.takeIf { isOnStage }, pose?.gesture), lights)
        }
    }

    fun destroy() = effects.values.forEach(HandEffect::destroy)
}
