package com.phamthang.base.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose

/**
 * Gives a hand to the form of the chosen effect for its gesture, and lets all others fade out.
 *
 * @param newForms is called when an effect is chosen for the first time
 */
class EffectDirector(private val newForms: (Effect) -> Map<HandGesture, EffectForm>) {

    private val effects = mutableMapOf<Effect, Map<HandGesture, EffectForm>>()

    fun update(
        time: Float,
        step: Float,
        pose: HandPose?,
        chosen: Effect,
        space: ViewSpace,
        lights: LightBatch
    ) {
        val hand = pose?.let { HandInSpace(it, space) }
        val forms = effects.getOrPut(chosen) { newForms(chosen) }
        val finishing = forms.values.firstOrNull { it.isFinishing }
        val onStage = pose?.let { forms[it.gesture] }?.takeIf { finishing == null || finishing === it }
        for (form in effects.values.flatMap { it.values }) {
            form.update(EffectFrame(time, step, hand.takeIf { form === onStage }, pose?.gesture, space), lights)
        }
    }
}
