package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Electric arcs that jump between two fingertips. The wider the gap, the wilder they get. */
class Lightning(private val random: Random = Random.Default) : HandEffect {

    /** A jagged path. Points are relative to its ends, so a bolt moves with the hand. */
    private class Bolt(
        val along: FloatArray,
        val away: FloatArray,
        /** How far the bolt arches away from the hand, in palm lengths. */
        val arch: Float,
        val strength: Float
    )

    private class Wisp(val fromIndexTip: Boolean, val angle: Float, val bolt: Bolt, val length: Float)

    private var bolts = emptyList<Bolt>()
    private var wisps = emptyList<Wisp>()
    private var sinceStrike = Float.MAX_VALUE
    private val sparks = Particles(MAX_SPARKS)
    private val sparkEmitter = Emitter(SPARKS_PER_SECOND)
    private var power = 0f
    private var hand: HandInSpace? = null

    override fun update(frame: EffectFrame, lights: LightBatch) {
        hand = frame.hand ?: hand
        power = approach(power, if (frame.hand != null) 1f else 0f, frame.step * FADE_SPEED)
        sparks.update(frame.step, drag = 2.5f, fall = 2f)
        sparks.draw(lights, brightness = 2f)
        val hand = hand ?: return
        if (power <= 0f) return

        sinceStrike += frame.step
        if (sinceStrike >= STRIKE_SECONDS) {
            sinceStrike = 0f
            strike()
        }
        if (frame.hand != null) throwSparks(hand, frame.step)
        val from = hand.indexTip
        val to = hand.middleTip
        bolts.forEach { drawBolt(it, from, to, hand, lights) }
        wisps.forEach { wisp ->
            val start = if (wisp.fromIndexTip) from else to
            val direction = atan2(hand.up.y, hand.up.x) + wisp.angle
            val length = hand.size * wisp.length
            val end = start + Vec3(cos(direction) * length, sin(direction) * length, 0f)
            drawBolt(wisp.bolt, start, end, hand, lights)
        }
        drawTip(from, hand.size, frame.time, lights)
        drawTip(to, hand.size, frame.time + 1f, lights)
    }

    private fun strike() {
        bolts = List(BOLTS) { index ->
            newBolt(
                BOLT_POINTS,
                arch = 0.08f + 0.3f * index * (0.7f + 0.6f * random.nextFloat()),
                strength = 1f - 0.22f * index
            )
        }
        wisps = List(WISPS) { index ->
            Wisp(
                fromIndexTip = index % 2 == 0,
                angle = (random.nextFloat() - 0.5f) * PI.toFloat(),
                bolt = newBolt(WISP_POINTS, arch = 0f, strength = 0.55f),
                length = 0.45f + 0.75f * random.nextFloat()
            )
        }
    }

    /** Halves the path again and again, moving each new middle by half as much as the last. */
    private fun newBolt(points: Int, arch: Float, strength: Float): Bolt {
        val away = FloatArray(points)
        var stride = points - 1
        var reach = 1f
        while (stride > 1) {
            for (start in 0 until points - 1 step stride) {
                val middle = start + stride / 2
                away[middle] = (away[start] + away[start + stride]) / 2 + (random.nextFloat() - 0.5f) * reach
            }
            stride /= 2
            reach *= 0.55f
        }
        return Bolt(FloatArray(points) { it / (points - 1f) }, away, arch, strength)
    }

    private fun drawBolt(bolt: Bolt, from: Vec3, to: Vec3, hand: HandInSpace, lights: LightBatch) {
        val path = to - from
        val reach = path.length * 0.35f + hand.size * (0.08f + 0.3f * bolt.arch)
        val across = path.normalizedOrNull()?.let { Vec3(-it.y, it.x, 0f) } ?: Vec3(0f, 1f, 0f)
        fun points(halfWidth: Float, color: LightColor, brightness: Float, heat: Float) =
            bolt.along.indices.map { index ->
                val along = bolt.along[index]
                val height = 4 * along * (1 - along) * bolt.arch * hand.size
                val point = from + path * along + across * (bolt.away[index] * reach) +
                    Vec3(hand.up.x, hand.up.y, 0f) * height
                LinePoint(point.x, point.y, hand.size * halfWidth, color, brightness * bolt.strength * power, heat)
            }
        lights.line(points(0.1f, BLUE, brightness = 0.35f, heat = 0f))
        lights.line(points(0.022f, ICE, brightness = 1.8f, heat = 1f))
    }

    private fun drawTip(tip: Vec3, size: Float, time: Float, lights: LightBatch) {
        val flicker = power * (0.85f + 0.15f * sin(time * 47f))
        lights.spot(tip.x, tip.y, size * 0.3f, BLUE, 0.45f * flicker)
        lights.spot(tip.x, tip.y, size * 0.09f, ICE, 1.6f * flicker, heat = 1.2f)
    }

    private fun throwSparks(hand: HandInSpace, step: Float) {
        repeat(sparkEmitter.count(step)) {
            val tip = if (random.nextBoolean()) hand.indexTip else hand.middleTip
            val angle = random.nextFloat() * TWO_PI
            val speed = hand.size * (0.8f + 2f * random.nextFloat())
            sparks.add(
                tip.x, tip.y, cos(angle) * speed, sin(angle) * speed,
                radius = hand.size * 0.03f, color = ICE, lifetime = 0.2f + 0.35f * random.nextFloat()
            )
        }
    }

    private companion object {
        val BLUE = LightColor(0.12f, 0.3f, 1f)
        val ICE = LightColor(0.35f, 0.7f, 1f)

        const val STRIKE_SECONDS = 0.055f
        const val FADE_SPEED = 7f
        const val BOLTS = 4
        const val WISPS = 5

        /** One more than a power of two, so that the path can be halved evenly. */
        const val BOLT_POINTS = 33
        const val WISP_POINTS = 17
        const val MAX_SPARKS = 90
        const val SPARKS_PER_SECOND = 70f
    }
}
