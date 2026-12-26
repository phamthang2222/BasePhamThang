package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Stars: one finger draws with a star, two fingers with a star and a moon, the palm carries a galaxy,
 * and a planet in the fist calls down a shower. These shapes come from Blender.
 *
 * @param newModel is called [STAR_MODELS] times
 */
fun starForms(
    random: Random = Random.Default,
    newModel: NewModel
): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to StarBrush(newModel(Part.ONE_FINGER), random, SUNSET) { hand, _ -> hand.indexTip },
    HandGesture.TWO_FINGERS to CombinedForm(
        StarBrush(newModel(TWIN_STAR), random, SUNSET, width = 0.8f, shapeSize = 0.42f, strokeSeconds = 0.9f) { hand, time ->
            hand.besideFingers(time * TWIST_SPEED)
        },
        StarBrush(newModel(TWIN_MOON), random, OCEAN, width = 0.8f, shapeSize = 0.42f, strokeSeconds = 0.9f) { hand, time ->
            hand.besideFingers(time * TWIST_SPEED + PI.toFloat())
        }
    ),
    HandGesture.OPEN_PALM to Galaxy(newModel(Part.OPEN_PALM), random),
    HandGesture.FIST to StarShower(newModel(Part.FIST), random)
)

const val STAR_MODELS = 5
private const val TWIN_STAR = "${Part.TWO_FINGERS}_star"
private const val TWIN_MOON = "${Part.TWO_FINGERS}_moon"

/** The colours that a trail of stars goes through as it fades. */
private class Palette(val fresh: LightColor, val middle: LightColor, val old: LightColor)

private val GOLD = LightColor(1f, 0.62f, 0.18f)
private val PINK = LightColor(1f, 0.2f, 0.5f)
private val VIOLET = LightColor(0.32f, 0.16f, 1f)
private val SKY = LightColor(0.25f, 0.7f, 1f)
private val SUNSET = Palette(GOLD, PINK, VIOLET)
private val OCEAN = Palette(LightColor(0.5f, 1f, 0.8f), SKY, LightColor(0.1f, 0.2f, 1f))

private const val TWIST_SPEED = 5f

/** A point that circles between the two fingertips. Two of them wind around each other. */
private fun HandInSpace.besideFingers(angle: Float): Vec3 =
    (indexTip + middleTip) * 0.5f + Vec3(cos(angle), sin(angle), 0f) * (size * 0.45f)

/** Draws a line of starlight that sheds dust and slowly fades. */
private class StarBrush(
    private val model: EffectModel,
    private val random: Random,
    private val palette: Palette,
    private val width: Float = 1f,
    /** Radius of the shape at the tip of the brush, in palm lengths. */
    private val shapeSize: Float = 0.6f,
    /** How long the line takes to fade. */
    private val strokeSeconds: Float = 1.8f,
    private val place: (hand: HandInSpace, time: Float) -> Vec3
) : EffectForm {

    private class Mark(val x: Float, val y: Float, val size: Float, var age: Float = 0f)

    /** The newest stroke is the last one. Lifting the finger starts another. */
    private val strokes = ArrayDeque<ArrayDeque<Mark>>()
    private var isDrawing = false
    private val dust = Particles(MAX_DUST)
    private val dustEmitter = Emitter(DUST_PER_SECOND * width * width)
    private var starGlow = 0f
    private var star = Vec3(0f, 0f, 0f)
    private var starSize = 0f

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = frame.hand
        ageStrokes(frame.step)
        if (hand != null) {
            draw(hand, frame.time)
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
            while (stroke.isNotEmpty() && stroke.first().age > strokeSeconds) stroke.removeFirst()
        }
        strokes.removeAll { it.isEmpty() }
    }

    private fun draw(hand: HandInSpace, time: Float) {
        star = place(hand, time)
        starSize = hand.size * width
        if (!isDrawing || strokes.isEmpty()) strokes.addLast(ArrayDeque())
        val stroke = strokes.last()
        val last = stroke.lastOrNull()
        val moved = if (last == null) Float.MAX_VALUE else hypot(star.x - last.x, star.y - last.y)
        // A resting finger must not pile up marks on one spot.
        if (moved > starSize * MARK_DISTANCE) stroke.addLast(Mark(star.x, star.y, starSize))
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
                color = palette.fresh.mix(palette.middle, random.nextFloat()),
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
        val used = (age / strokeSeconds).coerceIn(0f, 1f)
        val color = if (used < 0.4f) {
            palette.fresh.mix(palette.middle, used / 0.4f)
        } else {
            palette.middle.mix(palette.old, (used - 0.4f) / 0.6f)
        }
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
        if (starGlow <= 0f) return model.hide()
        val pulse = starGlow * (1f + 0.15f * sin(time * 9f))
        lights.spot(star.x, star.y, starSize * shapeSize * 0.7f, palette.middle, 0.5f * pulse)
        lights.spot(star.x, star.y, starSize * shapeSize * 0.27f, palette.fresh, 2f * pulse, heat = 1.5f)
        model.showFlat(star, starSize * shapeSize * starGlow, brightness = 1f, time * 1.5f)
    }

    private companion object {
        const val MARK_DISTANCE = 0.05f
        const val CURVE_STEPS = 3
        const val GLOW_WIDTH = 0.2f
        const val CORE_WIDTH = 0.055f
        const val STAR_FADE_SPEED = 6f
        const val MAX_DUST = 260
        const val DUST_PER_SECOND = 130f
    }
}

/** A spiral galaxy that lies on the palm and tilts with it. The glow around its stars is drawn here. */
private class Galaxy(private val model: EffectModel, random: Random) : EffectForm {

    /** A star that flares up now and then. Distances are in palm lengths. */
    private class Flare(val distance: Float, val angle: Float, val delay: Float)

    private val presence = Presence(fadeInSeconds = 0.6f, fadeOutSeconds = 0.3f)
    private val flares = List(FLARES) {
        val distance = RADIUS * (0.2f + 0.8f * random.nextFloat())
        Flare(distance, armAngle(it % ARMS, distance / RADIUS), delay = random.nextFloat() * TWO_PI)
    }

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return model.hide()
        val glow = presence.glow
        val growth = ease(glow)
        val phase = frame.time * SPEED
        // The model turns the other way round when seen from the front.
        val turn = -phase * TWO_PI / MODEL_SECONDS_PER_TURN
        model.showOn(hand, hand.center, hand.size * RADIUS * growth, glow, phase)
        for (arm in 0 until ARMS) {
            lights.line(List(CLOUD_POINTS) { index ->
                val used = (index + 1f) / CLOUD_POINTS
                val angle = armAngle(arm, used) + turn
                val point = hand.onPalm(cos(angle) * RADIUS * used * growth, sin(angle) * RADIUS * used * growth)
                LinePoint(
                    point.x, point.y, hand.size * (0.12f + 0.16f * used),
                    PINK.mix(VIOLET, used), 0.42f * glow * (1f - used)
                )
            })
        }
        for (flare in flares) {
            val light = sin(frame.time * 3f + flare.delay)
            val angle = flare.angle + turn
            val point = hand.onPalm(cos(angle) * flare.distance * growth, sin(angle) * flare.distance * growth)
            lights.spot(point.x, point.y, hand.size * 0.09f, SKY, 1.6f * light * glow, heat = 1.2f)
        }
        lights.glow(hand.center, hand.size * 0.55f, PINK, GOLD, glow)
    }

    private fun armAngle(arm: Int, used: Float) = arm * TWO_PI / ARMS + WINDING * used

    private companion object {
        const val FLARES = 24
        const val ARMS = 2
        const val CLOUD_POINTS = 26
        const val RADIUS = 1.5f
        const val SPEED = 2f

        // These two have to match tools/blender/stars.blend.
        const val WINDING = 4.6f
        const val MODEL_SECONDS_PER_TURN = 12f
    }
}

/** A planet grows around the fist out of starlight. Opening the hand calls down a meteor shower. */
private class StarShower(private val model: EffectModel, private val random: Random) : EffectForm {

    private class Meteor(val x: Float, val y: Float, val start: Float, val length: Float, val color: LightColor)

    private val presence = Presence()
    private val charge = FistCharge()
    private val inflow = Inflow(random, GOLD to PINK)
    private val blast = Particles(BLAST_PARTICLES)
    private val wave = ShockWave(outer = GOLD, inner = PINK)
    private var meteors = emptyList<Meteor>()
    private var meteorSize = 0f

    /** Grows faster as the charge fills up, so that the planet speeds up smoothly. */
    private var phase = 0f

    override val isFinishing: Boolean get() = charge.isReleasing

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (charge.update(frame) && hand != null) {
            wave.start(hand)
            inflow.clear()
            blast.burst(hand, BLAST_PARTICLES, speed = 6f, GOLD to PINK, random)
            startShower(hand, frame.space)
        }
        inflow.update(frame.step, isFlowing = frame.hand != null)
        if (hand != null && !charge.isReleasing) {
            val full = ease(charge.level)
            inflow.draw(hand.center, hand.size, presence.glow, lights)
            lights.glow(hand.center, hand.size * (0.6f + 0.8f * full), PINK, GOLD, presence.glow)
            val radius = hand.size * (0.7f + 0.8f * full) * presence.glow
            phase += frame.step * (1f + 3f * full)
            model.showOn(hand, hand.center, radius, brightness = 0.7f + 0.5f * full, phase)
        } else {
            model.hide()
        }
        wave.update(frame.step, lights)
        blast.update(frame.step, drag = 2.2f, fall = 0.6f)
        blast.draw(lights, brightness = 2f)
        drawShower(frame.space, lights)
    }

    private fun startShower(hand: HandInSpace, space: ViewSpace) {
        meteorSize = hand.size
        meteors = List(METEORS) { index ->
            Meteor(
                // Meteors fall to the left, so they start further to the right.
                x = space.width * (random.nextFloat() * 1.5f - 0.4f),
                y = space.height * (0.5f + 0.15f * random.nextFloat()),
                start = 0.15f + index * SHOWER_SECONDS / METEORS,
                length = 0.7f + 0.9f * random.nextFloat(),
                color = GOLD.mix(if (index % 2 == 0) PINK else SKY, random.nextFloat())
            )
        }
    }

    private fun drawShower(space: ViewSpace, lights: LightBatch) {
        if (meteors.isEmpty()) return
        val speed = space.height * 1.3f
        for (meteor in meteors) {
            val age = charge.sinceRelease - meteor.start
            if (age <= 0f || age * speed > space.height * 1.6f) continue
            val headX = meteor.x + FALL_X * speed * age
            val headY = meteor.y + FALL_Y * speed * age
            lights.line(List(METEOR_POINTS) { index ->
                val along = index / (METEOR_POINTS - 1f)
                val back = meteor.length * meteorSize * 2f * along
                val left = exp(-3f * along) * (1f - along)
                LinePoint(
                    headX - FALL_X * back, headY - FALL_Y * back,
                    meteorSize * 0.07f * (1f - 0.8f * along), meteor.color, 2.2f * left, heat = left
                )
            })
            val head = Vec3(headX, headY, 0f)
            lights.glow(head, meteorSize * 0.3f, meteor.color, GOLD, 1f)
            lights.star(head, meteorSize * 0.45f, GOLD, 0.8f, turn = age * 3f)
        }
        if (charge.sinceRelease > SHOWER_SECONDS + 2f) meteors = emptyList()
    }

    private companion object {
        const val BLAST_PARTICLES = 110
        const val METEORS = 40
        const val METEOR_POINTS = 10
        const val SHOWER_SECONDS = 1.8f

        /** The direction in which meteors fall, as a unit vector. */
        const val FALL_X = -0.5f
        const val FALL_Y = -0.866f
    }
}
