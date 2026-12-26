package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** A fist draws in light and packs it into an orb. Opening the hand sets it off. */
class EnergyOrb(private val random: Random = Random.Default) : HandEffect {

    /** A light on its way into the fist. Its place is relative to the fist, in palm lengths. */
    private class Mote(val angle: Float, val start: Float, val twist: Float, val color: LightColor) {
        var progress = 0f
    }

    private val motes = ArrayDeque<Mote>()
    private val moteEmitter = Emitter(MOTES_PER_SECOND)
    private val blast = Particles(BLAST_PARTICLES * 2)

    /** How full the orb is, from 0 to 1. */
    private var charge = 0f
    private var glow = 0f
    private var center = Vec3(0f, 0f, 0f)
    private var size = 0f

    private var blastAge = Float.MAX_VALUE
    private var blastCenter = center
    private var blastSize = 0f
    private var blastPower = 0f

    override val isFinishing: Boolean get() = blastAge < BLAST_HOLD_SECONDS

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = frame.hand
        if (hand != null) {
            center = hand.center
            size = hand.size
            charge = approach(charge, 1f, frame.step / CHARGE_SECONDS)
            repeat(moteEmitter.count(frame.step)) { motes.addLast(newMote()) }
        } else if (frame.gesture == HandGesture.OPEN_PALM && charge > CHARGE_TO_BLAST) {
            startBlast()
        } else {
            charge = approach(charge, 0f, frame.step / FADE_SECONDS)
        }
        glow = approach(glow, if (hand != null) 1f else 0f, frame.step / FADE_SECONDS)

        motes.forEach { it.progress += frame.step / MOTE_SECONDS }
        motes.removeAll { it.progress >= 1f }
        if (glow > 0f) {
            drawMotes(lights)
            drawOrb(frame.time, lights)
        }
        blastAge += frame.step
        blast.update(frame.step, drag = 2.2f)
        blast.draw(lights, brightness = 2f)
        drawShockWave(lights)
    }

    private fun newMote() = Mote(
        angle = random.nextFloat() * TWO_PI,
        start = 1.6f + 1.4f * random.nextFloat(),
        twist = 1.2f + 1.3f * random.nextFloat(),
        color = CYAN.mix(PURPLE, random.nextFloat())
    )

    private fun drawMotes(lights: LightBatch) {
        for (mote in motes) {
            // Each mote drags a short tail behind it.
            val tail = (0 until TAIL_POINTS).map { index ->
                val progress = (mote.progress - index * 0.035f).coerceAtLeast(0f)
                val distance = mote.start * (1 - progress * progress) * size
                val angle = mote.angle + mote.twist * progress * progress
                val fade = 1f - index / (TAIL_POINTS - 1f)
                LinePoint(
                    center.x + cos(angle) * distance, center.y + sin(angle) * distance,
                    size * 0.035f * (0.4f + 0.6f * fade), mote.color,
                    2f * fade * glow * minOf(1f, mote.progress * 5), heat = 0.8f * fade
                )
            }
            lights.line(tail)
        }
    }

    private fun drawOrb(time: Float, lights: LightBatch) {
        val full = ease(charge)
        val tremble = 1f + 0.06f * full * sin(time * 31f)
        val radius = size * (0.3f + 0.5f * full) * tremble
        lights.spot(center.x, center.y, radius * 2.4f, PURPLE, 0.4f * glow)
        lights.spot(center.x, center.y, radius * 1.3f, CYAN, 0.7f * glow)
        lights.spot(center.x, center.y, radius * 0.6f, CYAN, (0.6f + 1.4f * full) * glow, heat = 1.2f)
        for (ring in 0 until RINGS) {
            val turn = time * (2.2f + ring * 0.7f) + ring * TWO_PI / RINGS
            drawRing(radius * (1.25f + 0.18f * ring), turn, ring * TWO_PI / 6 + time * 0.5f, 1.3f * glow * full, lights)
        }
    }

    /** A circle seen at a slant. Its near side is brighter, which makes it look round. */
    private fun drawRing(radius: Float, turn: Float, slant: Float, brightness: Float, lights: LightBatch) {
        val points = (0 until RING_POINTS).map { index ->
            val angle = index * TWO_PI / RING_POINTS
            val long = cos(angle) * radius
            val short = sin(angle) * radius * RING_FLATNESS
            val nearness = 0.35f + 0.65f * (0.5f + 0.5f * sin(angle + turn))
            LinePoint(
                center.x + long * cos(slant) - short * sin(slant),
                center.y + long * sin(slant) + short * cos(slant),
                size * 0.028f, CYAN.mix(PURPLE, 1f - nearness), brightness * nearness, heat = 0.5f * nearness
            )
        }
        lights.line(points, isClosed = true)
    }

    private fun startBlast() {
        blastAge = 0f
        blastCenter = center
        blastSize = size
        blastPower = charge
        charge = 0f
        glow = 0f
        motes.clear()
        repeat((BLAST_PARTICLES * blastPower).toInt()) {
            val angle = random.nextFloat() * TWO_PI
            val speed = size * (1.5f + 6f * random.nextFloat())
            blast.add(
                center.x, center.y, cos(angle) * speed, sin(angle) * speed,
                radius = size * (0.03f + 0.05f * random.nextFloat()),
                color = CYAN.mix(PURPLE, random.nextFloat()),
                lifetime = 0.5f + 0.8f * random.nextFloat()
            )
        }
    }

    private fun drawShockWave(lights: LightBatch) {
        if (blastAge >= BLAST_SECONDS) return
        val progress = blastAge / BLAST_SECONDS
        val left = (1f - progress) * blastPower
        val flash = exp(-blastAge * 14f) * blastPower
        lights.spot(blastCenter.x, blastCenter.y, blastSize * 2.6f, CYAN, 0.9f * flash, heat = 0.8f)
        val radius = blastSize * 3.6f * (1f - (1f - progress) * (1f - progress))
        for ((scale, color) in listOf(1f to CYAN, 0.82f to PURPLE)) {
            val points = (0 until RING_POINTS).map { index ->
                val angle = index * TWO_PI / RING_POINTS
                LinePoint(
                    blastCenter.x + cos(angle) * radius * scale, blastCenter.y + sin(angle) * radius * scale,
                    blastSize * (0.05f + 0.2f * left), color, 1.5f * left * left, heat = 0.5f * left
                )
            }
            lights.line(points, isClosed = true)
        }
    }

    private companion object {
        val CYAN = LightColor(0.1f, 0.75f, 1f)
        val PURPLE = LightColor(0.55f, 0.15f, 1f)

        const val CHARGE_SECONDS = 1.4f
        const val CHARGE_TO_BLAST = 0.35f
        const val FADE_SECONDS = 0.3f
        const val MOTES_PER_SECOND = 60f
        const val MOTE_SECONDS = 0.9f
        const val TAIL_POINTS = 5
        const val RINGS = 3
        const val RING_POINTS = 48
        const val RING_FLATNESS = 0.32f
        const val BLAST_PARTICLES = 160
        const val BLAST_SECONDS = 0.9f

        /** The effect of the open palm waits this long, so that the blast can be seen. */
        const val BLAST_HOLD_SECONDS = 0.55f
    }
}
