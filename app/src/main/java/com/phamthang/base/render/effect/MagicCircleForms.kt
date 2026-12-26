package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3

/**
 * Magic in gold: a seal, a clock, a great circle and a star inside a gyroscope, all from Blender.
 *
 * @param newModel is called [CIRCLE_MODELS] times
 */
fun magicCircleForms(newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to MagicCircle(newModel(Part.ONE_FINGER), radius = 0.55f, speed = 2f) { it.indexTip },
    HandGesture.TWO_FINGERS to MagicCircle(newModel(Part.TWO_FINGERS), radius = 1f, speed = 1.5f) {
        (it.indexTip + it.middleTip) * 0.5f
    },
    HandGesture.OPEN_PALM to MagicCircle(newModel(Part.OPEN_PALM), radius = 1.35f, speed = 1f) { it.center },
    HandGesture.FIST to Gyroscope(List(ECHOES) { newModel(Part.FIST) })
)

private const val ECHOES = 3
const val CIRCLE_MODELS = 3 + ECHOES

private val GOLD = LightColor(1f, 0.5f, 0.1f)
private val AMBER = LightColor(1f, 0.25f, 0.03f)

/** A circle that turns over a part of the hand. [radius] is in palm lengths. */
private class MagicCircle(
    private val model: EffectModel,
    private val radius: Float,
    private val speed: Float,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return model.hide()
        model.showOn(hand, place(hand), hand.size * radius * ease(presence.glow), brightness = 1f, frame.time * speed)
    }
}

/** A gyroscope that closes in on the fist. Opening the hand sends it out in several echoes. */
private class Gyroscope(private val models: List<EffectModel>) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val charge = FistCharge()
    private val wave = ShockWave(outer = GOLD, inner = AMBER)
    private var origin: HandInSpace? = null

    /** Grows faster as the charge fills up, so that the rings speed up smoothly. */
    private var phase = 0f

    override val isFinishing: Boolean get() = charge.isReleasing

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (charge.update(frame) && hand != null) {
            origin = hand
            wave.start(hand)
        }
        phase += frame.step * (1f + 3f * charge.level)
        val burst = origin
        when {
            burst != null -> spread(burst)
            hand != null -> close(hand, lights)
            else -> models.forEach(EffectModel::hide)
        }
        wave.update(frame.step, lights)
    }

    private fun close(hand: HandInSpace, lights: LightBatch) {
        val full = ease(charge.level)
        val radius = hand.size * (1.4f - 0.4f * full) * ease(presence.glow)
        lights.spot(hand.center.x, hand.center.y, hand.size * (0.5f + 0.7f * full), GOLD, 0.6f * full * presence.glow)
        models.first().showOn(hand, hand.center, radius, brightness = 0.7f + 0.6f * full, phase)
        models.drop(1).forEach(EffectModel::hide)
    }

    private fun spread(hand: HandInSpace) {
        val progress = charge.sinceRelease / SPREAD_SECONDS
        if (progress >= 1f) {
            origin = null
            models.forEach(EffectModel::hide)
            return
        }
        val left = 1f - progress
        models.forEachIndexed { index, model ->
            val reach = 1f + (0.8f + 0.9f * index) * (1f - left * left)
            model.showOn(hand, hand.center, hand.size * reach, brightness = 1.3f * left * left, phase + index)
        }
    }

    private companion object {
        const val SPREAD_SECONDS = 0.8f
    }
}
