package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Dragons: a small one that winds around a finger, two that climb around each other, one that circles
 * the palm and an egg that hatches. They come from Blender. A dragon that is coiled like a spring
 * seems to slither when it turns around its axis, so its body needs no animation of its own.
 *
 * @param newModel is called [DRAGON_MODELS] times
 */
fun dragonForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to CoiledDragon(random, newModel(Part.ONE_FINGER), radius = 0.85f) {
        it.indexTip + it.up * (it.size * 0.2f)
    },
    HandGesture.TWO_FINGERS to CoiledDragon(random, newModel(Part.TWO_FINGERS), radius = 1.3f) {
        (it.indexTip + it.middleTip) * 0.5f + it.up * (it.size * 0.7f)
    },
    HandGesture.OPEN_PALM to CoiledDragon(random, newModel(Part.OPEN_PALM), radius = 1.45f) { it.center },
    HandGesture.FIST to DragonEgg(random, newModel(EGG), newModel(HATCHED))
)

const val DRAGON_MODELS = 5
private const val EGG = "${Part.FIST}_egg"
private const val HATCHED = "${Part.FIST}_dragon"

private val GOLD = LightColor(1f, 0.5f, 0.08f)
private val CRIMSON = LightColor(1f, 0.07f, 0.02f)

/** Sparks that rise from a dragon. */
private class Embers(private val random: Random) {

    private val embers = Particles(MAX_EMBERS)
    private val emitter = Emitter(EMBERS_PER_SECOND)

    fun update(step: Float, lights: LightBatch) {
        embers.update(step, drag = 1.2f, fall = -0.6f)
        embers.draw(lights, brightness = 1.5f, heat = 0.6f)
    }

    fun feed(center: Vec3, radius: Float, size: Float, step: Float) = repeat(emitter.count(step)) {
        val at = center + direction(random.angle(), radius * (0.4f + 0.6f * random.nextFloat()))
        val speed = direction(random.angle(), size * 0.4f)
        embers.add(
            at.x, at.y, speed.x, speed.y, radius = size * (0.015f + 0.03f * random.nextFloat()),
            color = GOLD, lifetime = 0.5f + 0.7f * random.nextFloat(), endColor = CRIMSON
        )
    }

    private companion object {
        const val MAX_EMBERS = 70
        const val EMBERS_PER_SECOND = 50f
    }
}

/** A dragon that winds around a part of the hand. [radius] is in palm lengths. */
private class CoiledDragon(
    random: Random,
    private val dragon: EffectModel,
    private val radius: Float,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.45f)
    private val embers = Embers(random)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        embers.update(frame.step, lights)
        val hand = presence.update(frame) ?: return dragon.hide()
        val center = place(hand)
        val size = hand.size * radius * ease(presence.glow)
        lights.spot(center.x, center.y, size * 1.3f, CRIMSON, 0.35f * presence.glow)
        lights.spot(center.x, center.y, size * 0.5f, GOLD, 0.25f * presence.glow)
        dragon.showOn(hand, center, size, presence.glow, frame.time * SPEED)
        if (frame.hand != null) embers.feed(center, size * 0.8f, hand.size, frame.step)
    }

    private companion object {
        const val SPEED = 1.6f
    }
}

/** An egg that glows and trembles in the fist. Opening the hand lets the dragon out. */
private class DragonEgg(
    private val random: Random,
    private val egg: EffectModel,
    private val dragon: EffectModel
) : ChargedForm(random, GOLD to CRIMSON) {

    private val embers = Embers(random)
    private val shells = Particles(SHELLS)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.95f + 0.2f * full) * glow
        val tremble = hand.right * (hand.size * 0.05f * full * sin(frame.time * 41f))
        val center = hand.center + tremble
        lights.spot(center.x, center.y, radius * 1.5f, CRIMSON, (0.3f + 0.3f * full) * glow)
        lights.spot(center.x, center.y, radius * 0.7f, GOLD, 0.9f * full * glow, heat = 0.5f * full)
        egg.showOn(hand, center, radius, brightness = 0.6f + 0.7f * full, phase * 0.6f)
        if (frame.hand != null) embers.feed(center, radius, hand.size, frame.step)
    }

    override fun hideCharge() = egg.hide()

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) =
        shells.burst(hand, SHELLS, speed = 6f, GOLD to CRIMSON, random)

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val used = age / FLIGHT_SECONDS
        if (used >= 1f) {
            dragon.hide()
            return false
        }
        val center = flight(hand, used)
        val ahead = (flight(hand, used + 0.02f) - center).normalizedOrNull() ?: hand.up
        val side = ahead cross Vec3(0f, 0f, 1f)
        val size = hand.size * (0.7f + 1.3f * ease(minOf(1f, used * 3f)))
        // Shrinks away at the end of its flight.
        val left = minOf(1f, (1f - used) * 4f)
        dragon.show(center, side, ahead, Vec3(0f, 0f, 1f), size * left, brightness = 1.2f, age * 2.5f)
        lights.line(List(TRAIL_POINTS) { index ->
            val along = index / (TRAIL_POINTS - 1f)
            val point = flight(hand, (used - 0.3f * along).coerceAtLeast(0f))
            LinePoint(
                point.x, point.y, hand.size * 0.28f * (1f - 0.7f * along), CRIMSON.mix(GOLD, 0.4f * (1f - along)),
                // Fades in behind the head, where the end of the line would show.
                0.55f * minOf(1f, along * 4f) * (1f - along) * left
            )
        })
        embers.feed(center, size * 0.6f, hand.size, frame.step)
        return true
    }

    /** Up out of the hand and once around it, in ever wider turns. */
    private fun flight(hand: HandInSpace, used: Float): Vec3 {
        val angle = PI.toFloat() * (-0.5f + 2.4f * used)
        val radius = hand.size * 2.6f * ease(minOf(1f, used * 1.6f))
        return hand.center + Vec3(cos(angle) * radius, (sin(angle) + 1f) * radius * 0.8f, 0f)
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        embers.update(frame.step, lights)
        shells.update(frame.step, drag = 1.8f, fall = 2f)
        shells.draw(lights, brightness = 2f)
    }

    private companion object {
        const val SHELLS = 120
        const val FLIGHT_SECONDS = 2.2f
        const val TRAIL_POINTS = 18
    }
}
