package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.cos
import kotlin.math.sin

/** Magic circles in gold. [newModel] is called once for every circle that can be on screen. */
fun magicCircleForms(newModel: () -> EffectModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to CircleStack(
        listOf(Layer(newModel(), radius = 0.55f, speed = 2f))
    ) { it.indexTip },
    HandGesture.TWO_FINGERS to CircleStack(
        listOf(Layer(newModel(), radius = 1.05f, speed = 1.5f), Layer(newModel(), radius = 0.55f, speed = -2.5f))
    ) { (it.indexTip + it.middleTip) * 0.5f },
    HandGesture.OPEN_PALM to CircleStack(
        listOf(Layer(newModel(), radius = 1.35f, speed = 1f))
    ) { it.center },
    HandGesture.FIST to CircleCharge(newModel(), newModel(), newModel())
)

/** How many circles [magicCircleForms] asks for: one, two, one and three. */
const val CIRCLE_COPIES = 7

private val GOLD = LightColor(1f, 0.5f, 0.1f)
private val AMBER = LightColor(1f, 0.25f, 0.03f)

/** @param radius in palm lengths */
private class Layer(val model: EffectModel, val radius: Float, val speed: Float)

/** Circles with the same centre, each spinning at its own speed. */
private class CircleStack(
    private val layers: List<Layer>,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        for (layer in layers) {
            if (hand == null) {
                layer.model.hide()
            } else {
                val radius = hand.size * layer.radius * ease(presence.glow)
                layer.model.showOn(hand, place(hand), radius, brightness = 1f, frame.time * layer.speed)
            }
        }
    }
}

/** Circles close in on the fist and turn around it. Opening the hand sends them out in layers. */
private class CircleCharge(private vararg val models: EffectModel) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val charge = FistCharge()
    private val wave = ShockWave(outer = GOLD, inner = AMBER)
    private var origin: HandInSpace? = null

    /** Grows faster as the charge fills up, so that the circles speed up smoothly. */
    private var phase = 0f

    override val isFinishing: Boolean get() = charge.isReleasing

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (charge.update(frame) && hand != null) {
            origin = hand
            wave.start(hand)
        }
        phase += frame.step * (1f + 4f * charge.level)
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
        val radius = hand.size * (1.5f - 0.5f * full) * ease(presence.glow)
        lights.spot(hand.center.x, hand.center.y, hand.size * (0.5f + 0.7f * full), GOLD, 0.6f * full * presence.glow)
        models.forEachIndexed { index, model ->
            // Like the rings of a gyroscope, each one leans over in another direction.
            val lean = 0.35f + 0.75f * full
            val turn = phase * 0.8f + index * TWO_PI / models.size
            val normal = Vec3(sin(lean) * cos(turn), sin(lean) * sin(turn), cos(lean))
            val up = (Vec3(0f, 1f, 0f) cross normal).normalizedOrNull() ?: hand.up
            model.show(
                hand.center, up cross normal, up, normal,
                radius * (1f - 0.12f * index), brightness = 0.6f + 0.6f * full, phase
            )
        }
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
            val reach = 1f + (1.1f + 1.1f * index) * (1f - left * left)
            model.showOn(hand, hand.center, hand.size * reach, brightness = 1.3f * left * left, phase + index)
        }
    }

    private companion object {
        const val SPREAD_SECONDS = 0.8f
    }
}
