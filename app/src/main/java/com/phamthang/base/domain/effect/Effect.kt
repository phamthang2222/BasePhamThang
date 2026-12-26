package com.phamthang.base.domain.effect

import com.phamthang.base.domain.hand.HandGesture

/** The effects that can be chosen, each for the gesture that carries it. */
enum class Effect(val gesture: HandGesture) {
    STAR_BRUSH(HandGesture.ONE_FINGER),
    LIGHTNING(HandGesture.TWO_FINGERS),
    MAGIC_CIRCLE(HandGesture.OPEN_PALM),
    ENERGY_ORB(HandGesture.FIST);

    companion object {
        fun forGesture(gesture: HandGesture): List<Effect> = entries.filter { it.gesture == gesture }
    }
}

/** The effect chosen for each gesture. A gesture that is missing has its effect turned off. */
data class EffectChoice(private val effects: Map<HandGesture, Effect>) {

    operator fun get(gesture: HandGesture): Effect? = effects[gesture]

    operator fun contains(effect: Effect): Boolean = effects[effect.gesture] == effect

    /** Goes through all effects of [gesture] in turn, then to off, then starts over. */
    fun next(gesture: HandGesture): EffectChoice {
        val options = Effect.forGesture(gesture)
        val current = effects[gesture]
        val next = if (current == null) options.firstOrNull() else options.getOrNull(options.indexOf(current) + 1)
        return EffectChoice(if (next == null) effects - gesture else effects + (gesture to next))
    }

    companion object {
        val DEFAULT = EffectChoice(
            HandGesture.entries.mapNotNull { gesture -> Effect.forGesture(gesture).firstOrNull() }
                .associateBy { it.gesture }
        )
    }
}
