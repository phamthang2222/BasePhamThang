package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.sin
import kotlin.random.Random

/**
 * Water: a drop, a stream that leaps from finger to finger, a ball with fish in it and a whirlpool.
 * These shapes come from Blender, the spray around them is drawn here.
 *
 * @param newModel is called [WATER_MODELS] times
 */
fun waterForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to WaterDrop(newModel(Part.ONE_FINGER)),
    HandGesture.TWO_FINGERS to LeapingStream(random, newModel(Part.TWO_FINGERS)),
    HandGesture.OPEN_PALM to FishBowl(random, newModel(Part.OPEN_PALM)),
    HandGesture.FIST to Whirlpool(random, newModel(WHIRL), newModel(SPLASH))
)

const val WATER_MODELS = 5
private const val WHIRL = "${Part.FIST}_whirl"
private const val SPLASH = "${Part.FIST}_splash"

private val AQUA = LightColor(0.12f, 0.65f, 1f)
private val DEPTH = LightColor(0.02f, 0.2f, 1f)

/** Drops that fly up and fall back. */
private class Spray(private val random: Random, capacity: Int, perSecond: Float) {

    private val drops = Particles(capacity)
    private val emitter = Emitter(perSecond)

    fun update(step: Float, lights: LightBatch) {
        drops.update(step, drag = 0.4f, fall = 3f)
        drops.draw(lights, brightness = 1.4f, heat = 0.6f)
    }

    fun feed(from: Vec3, up: Vec3, size: Float, step: Float) = repeat(emitter.count(step)) {
        val aside = direction(random.angle(), size * 0.9f * random.nextFloat())
        val rise = size * (0.8f + 1.4f * random.nextFloat())
        drops.add(
            from.x + aside.x * 0.2f, from.y + aside.y * 0.2f, up.x * rise + aside.x, up.y * rise + aside.y,
            radius = size * (0.02f + 0.035f * random.nextFloat()),
            color = AQUA, lifetime = 0.4f + 0.5f * random.nextFloat()
        )
    }
}

/** A drop that hangs above one fingertip, with ripples that spread below it. */
private class WaterDrop(private val drop: EffectModel) : EffectForm {

    private val presence = Presence()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return drop.hide()
        val glow = presence.glow
        val radius = hand.size * 0.42f * ease(glow)
        val center = hand.indexTip + hand.up * (radius * 1.25f + hand.size * 0.05f * sin(frame.time * 4f))
        lights.spot(center.x, center.y, radius * 1.5f, DEPTH, 0.45f * glow)
        lights.spot(center.x, center.y, radius * 0.5f, AQUA, 0.5f * glow)
        drop.showOn(hand, center, radius, glow, frame.time * 1.5f)
        for (ripple in 0 until RIPPLES) {
            val way = (frame.time * 0.8f + ripple / RIPPLES.toFloat()).mod(1f)
            lights.ring(
                hand.indexTip, hand.size * 0.6f * way, hand.size * 0.03f, AQUA, 1.1f * (1f - way) * glow, flatness = 0.35f
            )
        }
    }

    private companion object {
        const val RIPPLES = 2
    }
}

/** Water that leaps in an arch from one fingertip to the other. */
private class LeapingStream(random: Random, private val arch: EffectModel) : EffectForm {

    private val presence = Presence()
    private val spray = Spray(random, capacity = 90, perSecond = 80f)
    private var isLeft = false

    override fun update(frame: EffectFrame, lights: LightBatch) {
        spray.update(frame.step, lights)
        val hand = presence.update(frame) ?: return arch.hide()
        val tips = listOf(hand.indexTip, hand.middleTip)
        val radius = maxOf((tips[1] - tips[0]).length * 0.6f, hand.size * MIN_RADIUS) * ease(presence.glow)
        val center = (tips[0] + tips[1]) * 0.5f + hand.up * (radius * 0.5f)
        lights.spot(center.x, center.y, radius * 1.4f, DEPTH, 0.45f * presence.glow)
        for (tip in tips) lights.spot(tip.x, tip.y, hand.size * 0.22f, AQUA, 0.8f * presence.glow, heat = 0.5f)
        arch.showOn(hand, center, radius, presence.glow, frame.time * 1.5f)
        if (frame.hand != null) {
            isLeft = !isLeft
            spray.feed(tips[if (isLeft) 0 else 1], hand.up, hand.size, frame.step)
        }
    }

    private companion object {
        /** In palm lengths. Keeps the arch visible when the fingers are close together. */
        const val MIN_RADIUS = 0.6f
    }
}

/** A ball of water on the open palm, with fish that swim in it. */
private class FishBowl(private val random: Random, private val bowl: EffectModel) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val bubbles = Particles(MAX_BUBBLES)
    private val emitter = Emitter(BUBBLES_PER_SECOND)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        bubbles.update(frame.step, drag = 1f, fall = -0.7f)
        bubbles.draw(lights, brightness = 1.1f, heat = 0.5f)
        val hand = presence.update(frame) ?: return bowl.hide()
        val glow = presence.glow
        val radius = hand.size * RADIUS * ease(glow) * (1f + 0.02f * sin(frame.time * 4f))
        lights.spot(hand.center.x, hand.center.y, radius * 1.5f, DEPTH, 0.5f * glow)
        lights.spot(hand.center.x, hand.center.y, radius, AQUA, 0.18f * glow)
        lights.ring(hand.center, radius, hand.size * 0.12f, AQUA, 0.45f * glow)
        // Water stays level when the hand tilts.
        bowl.showFlat(hand.center, radius, glow, frame.time)
        if (frame.hand == null) return
        repeat(emitter.count(frame.step)) {
            val at = hand.center + direction(random.angle(), radius * 0.6f * random.nextFloat())
            bubbles.add(
                at.x, at.y, 0f, hand.size * 0.2f, radius = hand.size * (0.02f + 0.03f * random.nextFloat()),
                color = AQUA, lifetime = 0.5f + 0.5f * random.nextFloat()
            )
        }
    }

    private companion object {
        const val RADIUS = 1.05f
        const val MAX_BUBBLES = 30
        const val BUBBLES_PER_SECOND = 18f
    }
}

/** A whirlpool that spins up around the fist. Opening the hand sends out a wave. */
private class Whirlpool(
    private val random: Random,
    private val whirl: EffectModel,
    private val splash: EffectModel
) : ChargedForm(random, AQUA to DEPTH) {

    private val spray = Spray(random, capacity = 90, perSecond = 80f)
    private val drops = Particles(DROPS)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.95f + 0.35f * full) * glow
        lights.spot(hand.center.x, hand.center.y, radius * 1.3f, DEPTH, (0.35f + 0.3f * full) * glow)
        // Leans towards the viewer, so that one can look into it.
        val normal = (hand.normal - hand.up * LEAN).normalizedOrNull() ?: hand.normal
        whirl.show(
            hand.center, hand.right, normal cross hand.right, normal, radius, brightness = 0.6f + 0.5f * full, phase
        )
        if (frame.hand != null) spray.feed(hand.center + hand.up * (radius * 0.5f), hand.up, hand.size * (0.5f + full), frame.step)
    }

    override fun hideCharge() = whirl.hide()

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) =
        drops.burst(hand, DROPS, speed = 8f, AQUA to DEPTH, random)

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / WAVE_SECONDS
        if (left <= 0f) {
            splash.hide()
            return false
        }
        val reach = 0.8f + 2.8f * (1f - left * left)
        splash.showOn(hand, hand.center, hand.size * reach, brightness = 1.3f * left, age * 2f)
        return true
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        spray.update(frame.step, lights)
        drops.update(frame.step, drag = 1.2f, fall = 3.5f)
        drops.draw(lights, brightness = 1.8f, heat = 0.7f)
    }

    private companion object {
        const val LEAN = 0.55f
        const val DROPS = 170
        const val WAVE_SECONDS = 0.9f
    }
}
