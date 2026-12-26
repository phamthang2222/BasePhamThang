package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Energy: orbs of light with rings that circle around them. The rings and the cage inside come from
 * Blender.
 *
 * @param newOrb is called [ORB_COPIES] times
 */
fun energyForms(random: Random = Random.Default, newOrb: () -> EffectModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FloatingOrb(newOrb(), radius = 0.38f) { it.indexTip },
    HandGesture.TWO_FINGERS to EnergyStream(listOf(newOrb(), newOrb())),
    HandGesture.OPEN_PALM to FloatingOrb(newOrb(), radius = 1f) { it.center },
    HandGesture.FIST to EnergyCharge(random, newOrb())
)

const val ORB_COPIES = 5

private val CYAN = LightColor(0.1f, 0.75f, 1f)
private val PURPLE = LightColor(0.55f, 0.15f, 1f)

private fun LightBatch.orbGlow(center: Vec3, radius: Float, brightness: Float) {
    spot(center.x, center.y, radius * 1.5f, PURPLE, 0.35f * brightness)
    spot(center.x, center.y, radius * 0.85f, CYAN, 0.55f * brightness)
    spot(center.x, center.y, radius * 0.3f, CYAN, 1.1f * brightness, heat = 0.9f)
}

/** An orb that hovers over a part of the hand. [radius] is in palm lengths. */
private class FloatingOrb(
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

/** Strands of energy that wind around each other from one fingertip to the other. */
private class EnergyStream(private val orbs: List<EffectModel>) : EffectForm {

    private val presence = Presence()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return orbs.forEach(EffectModel::hide)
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
        listOf(from, hand.middleTip).forEachIndexed { index, tip ->
            lights.orbGlow(tip, hand.size * 0.2f, presence.glow)
            orbs[index].showOn(hand, tip, hand.size * 0.24f, presence.glow, frame.time * 3f + index)
        }
    }

    private companion object {
        const val STRANDS = 3
        const val POINTS = 28
    }
}

/** A fist draws in light and packs it into an orb. Opening the hand sets it off. */
private class EnergyCharge(private val random: Random, private val model: EffectModel) : EffectForm {

    private val presence = Presence()
    private val charge = FistCharge()
    private val inflow = Inflow(random, CYAN to PURPLE)
    private val blast = Particles(BLAST_PARTICLES)
    private val wave = ShockWave(outer = CYAN, inner = PURPLE)

    /** Grows faster as the charge fills up, so that the rings speed up smoothly. */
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
            phase += frame.step * (2f + 6f * full)
            val radius = hand.size * (0.5f + 0.6f * full) * tremble * presence.glow
            lights.orbGlow(hand.center, radius, presence.glow * (0.5f + 0.7f * full))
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
