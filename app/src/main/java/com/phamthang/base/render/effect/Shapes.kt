package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** A circle of light. [flatness] below 1 makes it look tilted, and [slant] turns it on the screen. */
internal fun LightBatch.ring(
    center: Vec3,
    radius: Float,
    halfWidth: Float,
    color: LightColor,
    brightness: Float,
    heat: Float = 0f,
    flatness: Float = 1f,
    slant: Float = 0f,
    /** Dims the ring depending on the angle, from 0 to 1. */
    shade: (Float) -> Float = { 1f }
) {
    val points = List(RING_POINTS) { index ->
        val angle = index * TWO_PI / RING_POINTS
        val long = cos(angle) * radius
        val short = sin(angle) * radius * flatness
        val light = shade(angle)
        LinePoint(
            center.x + long * cos(slant) - short * sin(slant),
            center.y + long * sin(slant) + short * cos(slant),
            halfWidth, color, brightness * light, heat * light
        )
    }
    line(points, isClosed = true)
}

/** A star with four long and four short rays. */
internal fun LightBatch.star(center: Vec3, size: Float, color: LightColor, brightness: Float, turn: Float) {
    for (ray in 0 until 4) {
        val length = if (ray % 2 == 0) 0.6f else 0.32f
        streak(
            center.x, center.y, size * length, size * 0.035f, turn + ray * PI.toFloat() / 4,
            color, 1.8f * brightness, heat = 1f
        )
    }
}

/** A bright core inside a wide halo. */
internal fun LightBatch.glow(center: Vec3, radius: Float, halo: LightColor, core: LightColor, brightness: Float) {
    spot(center.x, center.y, radius, halo, 0.45f * brightness)
    spot(center.x, center.y, radius * 0.35f, core, 1.7f * brightness, heat = 1.3f)
}

/** Rings of light that spread from the hand when a charge goes off, with a short flash. */
internal class ShockWave(private val outer: LightColor, private val inner: LightColor) {

    private var center = Vec3(0f, 0f, 0f)
    private var size = 0f
    private var age = Float.MAX_VALUE

    fun start(hand: HandInSpace) {
        center = hand.center
        size = hand.size
        age = 0f
    }

    fun update(step: Float, lights: LightBatch) {
        if (age >= SECONDS) return
        val progress = age / SECONDS
        val left = 1f - progress
        val radius = size * 3.6f * (1f - left * left)
        val flash = exp(-age * 14f)
        lights.spot(center.x, center.y, size * 2.6f, outer, 0.9f * flash, heat = 0.8f)
        for ((scale, color) in listOf(1f to outer, 0.82f to inner)) {
            lights.ring(
                center, radius * scale, size * (0.05f + 0.2f * left), color, 1.5f * left * left, heat = 0.5f * left
            )
        }
        age += step
    }

    private companion object {
        const val SECONDS = 0.9f
    }
}

/** Lights that spiral into a fist, each with a short tail. */
internal class Inflow(private val random: Random, private val colors: Pair<LightColor, LightColor>) {

    /** Its place is relative to the fist, in palm lengths. */
    private class Mote(val angle: Float, val start: Float, val twist: Float, val color: LightColor) {
        var progress = 0f
    }

    private val motes = ArrayDeque<Mote>()
    private val emitter = Emitter(MOTES_PER_SECOND)

    fun update(step: Float, isFlowing: Boolean) {
        motes.forEach { it.progress += step / MOTE_SECONDS }
        motes.removeAll { it.progress >= 1f }
        if (!isFlowing) return
        repeat(emitter.count(step)) {
            motes.addLast(
                Mote(
                    angle = random.nextFloat() * TWO_PI,
                    start = 1.6f + 1.4f * random.nextFloat(),
                    twist = 1.2f + 1.3f * random.nextFloat(),
                    color = colors.first.mix(colors.second, random.nextFloat())
                )
            )
        }
    }

    fun clear() = motes.clear()

    fun draw(center: Vec3, size: Float, brightness: Float, lights: LightBatch) = motes.forEach { mote ->
        lights.line(List(TAIL_POINTS) { index ->
            val progress = (mote.progress - index * 0.035f).coerceAtLeast(0f)
            val distance = mote.start * (1 - progress * progress) * size
            val angle = mote.angle + mote.twist * progress * progress
            val fade = 1f - index / (TAIL_POINTS - 1f)
            LinePoint(
                center.x + cos(angle) * distance, center.y + sin(angle) * distance,
                size * 0.035f * (0.4f + 0.6f * fade), mote.color,
                2f * fade * brightness * minOf(1f, mote.progress * 5), heat = 0.8f * fade
            )
        })
    }

    private companion object {
        const val MOTES_PER_SECOND = 60f
        const val MOTE_SECONDS = 0.9f
        const val TAIL_POINTS = 5
    }
}

/** Throws [count] lights out of the hand in all directions. [speed] is in palm lengths per second. */
internal fun Particles.burst(
    hand: HandInSpace,
    count: Int,
    speed: Float,
    colors: Pair<LightColor, LightColor>,
    random: Random
) = repeat(count) {
    val angle = random.nextFloat() * TWO_PI
    val pace = hand.size * speed * (0.2f + 0.8f * random.nextFloat())
    add(
        hand.center.x, hand.center.y, cos(angle) * pace, sin(angle) * pace,
        radius = hand.size * (0.03f + 0.05f * random.nextFloat()),
        color = colors.first.mix(colors.second, random.nextFloat()),
        lifetime = 0.5f + 0.8f * random.nextFloat()
    )
}

private const val RING_POINTS = 48
