package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** The index finger draws a line of starlight that sheds dust and slowly fades. */
class StarBrush(private val random: Random = Random.Default) : HandEffect {

    private class Mark(val x: Float, val y: Float, val size: Float, var age: Float = 0f)

    /** The newest stroke is the last one. Lifting the finger starts another. */
    private val strokes = ArrayDeque<ArrayDeque<Mark>>()
    private var isDrawing = false
    private val dust = Particles(MAX_DUST)
    private val dustEmitter = Emitter(DUST_PER_SECOND)
    private var starGlow = 0f
    private var star = Vec3(0f, 0f, 0f)
    private var starSize = 0f

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = frame.hand
        ageStrokes(frame.step)
        if (hand != null) {
            draw(hand)
            shedDust(hand, frame.step)
        }
        isDrawing = hand != null
        dust.update(frame.step, drag = 1.5f, fall = 0.5f)

        strokes.forEach { drawStroke(it, lights) }
        drawTwinklingDust(frame.time, lights)
        starGlow = approach(starGlow, if (hand != null) 1f else 0f, frame.step * STAR_FADE_SPEED)
        drawStar(frame.time, lights)
    }

    private fun ageStrokes(step: Float) {
        strokes.forEach { stroke ->
            stroke.forEach { it.age += step }
            while (stroke.isNotEmpty() && stroke.first().age > STROKE_SECONDS) stroke.removeFirst()
        }
        strokes.removeAll { it.isEmpty() }
    }

    private fun draw(hand: HandInSpace) {
        star = hand.indexTip
        starSize = hand.size
        if (!isDrawing || strokes.isEmpty()) strokes.addLast(ArrayDeque())
        val stroke = strokes.last()
        val last = stroke.lastOrNull()
        val moved = if (last == null) Float.MAX_VALUE else hypot(star.x - last.x, star.y - last.y)
        // A resting finger must not pile up marks on one spot.
        if (moved > hand.size * MARK_DISTANCE) stroke.addLast(Mark(star.x, star.y, hand.size))
    }

    private fun shedDust(hand: HandInSpace, step: Float) {
        repeat(dustEmitter.count(step)) {
            val angle = random.nextFloat() * TWO_PI
            val speed = hand.size * (0.1f + 0.7f * random.nextFloat())
            dust.add(
                x = star.x + cos(angle) * hand.size * 0.05f,
                y = star.y + sin(angle) * hand.size * 0.05f,
                speedX = cos(angle) * speed,
                speedY = sin(angle) * speed,
                radius = hand.size * (0.02f + 0.035f * random.nextFloat()),
                color = GOLD.mix(PINK, random.nextFloat()),
                lifetime = 0.6f + random.nextFloat()
            )
        }
    }

    private fun drawStroke(marks: List<Mark>, lights: LightBatch) {
        val live = if (isDrawing && marks === strokes.last()) marks + Mark(star.x, star.y, starSize) else marks
        val curve = smooth(live)
        lights.line(curve.map { it.toLinePoint(GLOW_WIDTH, brightness = 0.45f, heat = 0f) })
        lights.line(curve.map { it.toLinePoint(CORE_WIDTH, brightness = 1.6f, heat = 0.7f) })
    }

    private fun Mark.toLinePoint(width: Float, brightness: Float, heat: Float): LinePoint {
        val used = (age / STROKE_SECONDS).coerceIn(0f, 1f)
        val color = if (used < 0.4f) GOLD.mix(PINK, used / 0.4f) else PINK.mix(VIOLET, (used - 0.4f) / 0.6f)
        val left = 1f - used
        return LinePoint(x, y, size * width * (0.25f + 0.75f * left), color, brightness * left, heat * left)
    }

    /** Rounds the corners between the marks with a Catmull-Rom curve. */
    private fun smooth(marks: List<Mark>): List<Mark> {
        if (marks.size < 3) return marks
        val result = ArrayList<Mark>(marks.size * CURVE_STEPS)
        for (index in 0 until marks.lastIndex) {
            val a = marks[maxOf(index - 1, 0)]
            val b = marks[index]
            val c = marks[index + 1]
            val d = marks[minOf(index + 2, marks.lastIndex)]
            for (part in 0 until CURVE_STEPS) {
                val t = part / CURVE_STEPS.toFloat()
                result += Mark(
                    x = curve(a.x, b.x, c.x, d.x, t),
                    y = curve(a.y, b.y, c.y, d.y, t),
                    size = b.size + (c.size - b.size) * t,
                    age = b.age + (c.age - b.age) * t
                )
            }
        }
        return result.also { it += marks.last() }
    }

    private fun curve(a: Float, b: Float, c: Float, d: Float, t: Float): Float = 0.5f * (
        2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t
        )

    private fun drawTwinklingDust(time: Float, lights: LightBatch) =
        dust.draw(lights, brightness = 1.6f + 0.6f * sin(time * 23f))

    private fun drawStar(time: Float, lights: LightBatch) {
        if (starGlow <= 0f) return
        val pulse = starGlow * (1f + 0.15f * sin(time * 9f))
        lights.spot(star.x, star.y, starSize * 0.42f, PINK, 0.5f * pulse)
        lights.spot(star.x, star.y, starSize * 0.16f, GOLD, 2f * pulse, heat = 1.5f)
        for (ray in 0 until 4) {
            val length = if (ray % 2 == 0) 0.6f else 0.32f
            val angle = time * 0.8f + ray * PI.toFloat() / 4
            lights.streak(
                star.x, star.y, starSize * length * pulse, starSize * 0.035f, angle, GOLD, 1.8f * starGlow, 1f
            )
        }
    }

    private companion object {
        val GOLD = LightColor(1f, 0.62f, 0.18f)
        val PINK = LightColor(1f, 0.2f, 0.5f)
        val VIOLET = LightColor(0.32f, 0.16f, 1f)

        const val STROKE_SECONDS = 1.8f
        const val MARK_DISTANCE = 0.05f
        const val CURVE_STEPS = 3
        const val GLOW_WIDTH = 0.2f
        const val CORE_WIDTH = 0.055f
        const val STAR_FADE_SPEED = 6f
        const val MAX_DUST = 260
        const val DUST_PER_SECOND = 130f
    }
}
