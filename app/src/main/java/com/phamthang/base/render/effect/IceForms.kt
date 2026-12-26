package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Ice: a spike, a bow, a great snowflake and a block that shatters. The crystals come from Blender,
 * the snow and the frost around them are drawn here.
 *
 * @param newModel is called [ICE_MODELS] times
 */
fun iceForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FrozenShape(random, newModel(Part.ONE_FINGER), radius = 0.5f, speed = 1.5f) {
        it.indexTip + it.up * (it.size * 0.42f)
    },
    HandGesture.TWO_FINGERS to FrozenShape(random, newModel(Part.TWO_FINGERS), radius = 0.95f, speed = 1f) {
        (it.indexTip + it.middleTip) * 0.5f + it.up * (it.size * 0.55f)
    },
    HandGesture.OPEN_PALM to FrozenShape(random, newModel(Part.OPEN_PALM), radius = 1.3f, speed = 1f) { it.center },
    HandGesture.FIST to IceBlock(random, newModel(BLOCK), newModel(SHARDS))
)

const val ICE_MODELS = 5
private const val BLOCK = "${Part.FIST}_block"
private const val SHARDS = "${Part.FIST}_shards"

private val FROST = LightColor(0.45f, 0.8f, 1f)
private val DEEP = LightColor(0.06f, 0.28f, 1f)

/** Flakes that sink slowly and sway on the way. */
private class Snow(private val random: Random) {

    private val flakes = Particles(MAX_FLAKES)
    private val emitter = Emitter(FLAKES_PER_SECOND)

    fun update(step: Float, lights: LightBatch) {
        flakes.update(step, drag = 0.8f, fall = 0.35f)
        flakes.draw(lights, brightness = 1.4f, heat = 0.7f)
    }

    fun feed(center: Vec3, radius: Float, size: Float, step: Float) = repeat(emitter.count(step)) {
        val angle = random.nextFloat() * TWO_PI
        val distance = radius * (0.4f + 0.8f * random.nextFloat())
        flakes.add(
            center.x + cos(angle) * distance, center.y + sin(angle) * distance,
            (random.nextFloat() - 0.5f) * size * 0.8f, (random.nextFloat() - 0.6f) * size * 0.6f,
            radius = size * (0.018f + 0.035f * random.nextFloat()),
            color = FROST, lifetime = 0.7f + 1.1f * random.nextFloat()
        )
    }

    private companion object {
        const val MAX_FLAKES = 80
        const val FLAKES_PER_SECOND = 50f
    }
}

/** A shape of ice in a flurry of snow. [radius] is in palm lengths. */
private class FrozenShape(
    random: Random,
    private val model: EffectModel,
    private val radius: Float,
    private val speed: Float,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val snow = Snow(random)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        snow.update(frame.step, lights)
        val hand = presence.update(frame) ?: return model.hide()
        val center = place(hand)
        val size = hand.size * radius * ease(presence.glow)
        lights.spot(center.x, center.y, size * 1.4f, DEEP, 0.4f * presence.glow)
        lights.spot(center.x, center.y, size * 0.5f, FROST, 0.35f * presence.glow)
        model.showOn(hand, center, size, presence.glow, frame.time * speed)
        if (frame.hand != null) snow.feed(center, size, hand.size, frame.step)
    }
}

/** Ice that freezes around the fist. Opening the hand shatters it. */
private class IceBlock(
    private val random: Random,
    private val block: EffectModel,
    private val shards: EffectModel
) : ChargedForm(random, FROST to DEEP) {

    private val snow = Snow(random)
    private val splinters = Particles(SPLINTERS)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.75f + 0.4f * full) * glow
        lights.spot(hand.center.x, hand.center.y, radius * 1.5f, DEEP, (0.3f + 0.3f * full) * glow)
        lights.spot(hand.center.x, hand.center.y, radius * 0.7f, FROST, 0.5f * full * glow)
        block.showOn(hand, hand.center, radius, brightness = 0.6f + 0.6f * full, phase * 0.7f)
        if (frame.hand != null) snow.feed(hand.center, radius, hand.size, frame.step)
    }

    override fun hideCharge() = block.hide()

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) =
        splinters.burst(hand, SPLINTERS, speed = 7f, FROST to DEEP, random)

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / SHATTER_SECONDS
        if (left <= 0f) {
            shards.hide()
            return false
        }
        val reach = 0.9f + 2.8f * (1f - left * left)
        shards.showOn(hand, hand.center, hand.size * reach, brightness = 1.4f * left, age * 3f)
        return true
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        snow.update(frame.step, lights)
        splinters.update(frame.step, drag = 1.8f, fall = 1.6f)
        splinters.draw(lights, brightness = 2f)
    }

    private companion object {
        const val SPLINTERS = 130
        const val SHATTER_SECONDS = 0.85f
    }
}
