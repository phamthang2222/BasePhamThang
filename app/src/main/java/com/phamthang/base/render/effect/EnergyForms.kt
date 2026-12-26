package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Energy: a crystal, a double helix, an atom and a shield, all from Blender. Their glow and the light
 * that flows around them are drawn here.
 *
 * @param newModel is called [ENERGY_MODELS] times
 */
fun energyForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FloatingShape(newModel(Part.ONE_FINGER), radius = 0.42f) {
        it.indexTip + it.up * (it.size * 0.5f)
    },
    HandGesture.TWO_FINGERS to EnergyHelix(newModel(Part.TWO_FINGERS)),
    HandGesture.OPEN_PALM to FloatingShape(newModel(Part.OPEN_PALM), radius = 1f) { it.center },
    HandGesture.FIST to EnergyShield(random, newModel(Part.FIST))
)

const val ENERGY_MODELS = 4

private val CYAN = LightColor(0.1f, 0.75f, 1f)
private val PURPLE = LightColor(0.55f, 0.15f, 1f)

private fun LightBatch.orbGlow(center: Vec3, radius: Float, brightness: Float) {
    spot(center.x, center.y, radius * 1.5f, PURPLE, 0.35f * brightness)
    spot(center.x, center.y, radius * 0.85f, CYAN, 0.55f * brightness)
    spot(center.x, center.y, radius * 0.3f, CYAN, 1.1f * brightness, heat = 0.9f)
}

/** A glowing shape that hovers over a part of the hand. [radius] is in palm lengths. */
private class FloatingShape(
    private val model: EffectModel,
    private val radius: Float,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.3f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return model.hide()
        val pulse = 1f + 0.05f * sin(frame.time * 5f)
        val size = hand.size * radius * ease(presence.glow) * pulse
        lights.orbGlow(place(hand), size, presence.glow)
        model.showOn(hand, place(hand), size, presence.glow, frame.time * 2.5f)
    }
}

/** A double helix that rises from two fingertips, which feed it with strands of energy. */
private class EnergyHelix(private val helix: EffectModel) : EffectForm {

    private val presence = Presence()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return helix.hide()
        val from = hand.indexTip
        val path = hand.middleTip - from
        val upwards = Vec3(hand.up.x, hand.up.y, 0f)
        for (strand in 0 until STRANDS) {
            val phase = strand * TWO_PI / STRANDS
            val color = CYAN.mix(PURPLE, strand / (STRANDS - 1f))
            fun points(width: Float, brightness: Float, heat: Float) = List(POINTS) { index ->
                val along = index / (POINTS - 1f)
                val arch = sin(along * PI.toFloat())
                val wave = sin(along * 8f - frame.time * 7f + phase)
                // Knots of light travel along the strand.
                val flow = 0.45f + 0.55f * sin(along * 12f - frame.time * 11f + phase * 2)
                val point = from + path * along + upwards * (hand.size * arch * (0.32f + 0.2f * wave))
                LinePoint(
                    point.x, point.y, hand.size * width, color, brightness * presence.glow * (0.4f + 0.6f * flow.coerceAtLeast(0f)), heat
                )
            }
            lights.line(points(width = 0.1f, brightness = 0.3f, heat = 0f))
            lights.line(points(width = 0.022f, brightness = 1.6f, heat = 0.5f))
        }
        lights.orbGlow(from, hand.size * 0.2f, presence.glow)
        lights.orbGlow(hand.middleTip, hand.size * 0.2f, presence.glow)
        val radius = hand.size * HELIX_RADIUS * ease(presence.glow)
        val center = from + path * 0.5f + hand.up * (radius + hand.size * 0.1f)
        lights.spot(center.x, center.y, radius, PURPLE, 0.35f * presence.glow)
        helix.showOn(hand, center, radius, presence.glow, frame.time * 1.5f)
    }

    private companion object {
        const val HELIX_RADIUS = 0.8f
        const val STRANDS = 3
        const val POINTS = 28
    }
}

/** A shield closes around a fist that draws in light. Opening the hand sets it off. */
private class EnergyShield(private val random: Random, private val model: EffectModel) : EffectForm {

    private val presence = Presence()
    private val charge = FistCharge()
    private val inflow = Inflow(random, CYAN to PURPLE)
    private val blast = Particles(BLAST_PARTICLES)
    private val wave = ShockWave(outer = CYAN, inner = PURPLE)

    /** Grows faster as the charge fills up, so that the shield speeds up smoothly. */
    private var phase = 0f

    override val isFinishing: Boolean get() = charge.isReleasing

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (charge.update(frame) && hand != null) {
            wave.start(hand)
            inflow.clear()
            blast.burst(hand, BLAST_PARTICLES, speed = 7.5f, CYAN to PURPLE, random)
        }
        inflow.update(frame.step, isFlowing = frame.hand != null)
        if (hand != null && !charge.isReleasing) {
            val full = ease(charge.level)
            val tremble = 1f + 0.06f * full * sin(frame.time * 31f)
            inflow.draw(hand.center, hand.size, presence.glow, lights)
            phase += frame.step * (1f + 5f * full)
            val radius = hand.size * (1.15f - 0.25f * full) * tremble * presence.glow
            lights.orbGlow(hand.center, hand.size * (0.5f + 0.6f * full), presence.glow * (0.4f + 0.7f * full))
            model.showOn(hand, hand.center, radius, brightness = 0.5f + 0.7f * full, phase)
        } else {
            model.hide()
        }
        wave.update(frame.step, lights)
        blast.update(frame.step, drag = 2.2f)
        blast.draw(lights, brightness = 2f)
    }

    private companion object {
        const val BLAST_PARTICLES = 160
    }
}
