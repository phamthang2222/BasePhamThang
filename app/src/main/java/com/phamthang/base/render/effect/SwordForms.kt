package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.sin
import kotlin.random.Random

/**
 * Swords: one that flies above a finger, two that cross, a wheel of eight and a circle of eight that
 * stands guard around the fist. They come from Blender; the light on their blades is drawn here.
 *
 * @param newModel is called [SWORD_MODELS] times
 */
fun swordForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FlyingSword(newModel(Part.ONE_FINGER)),
    HandGesture.TWO_FINGERS to DrawnSwords(random, newModel(Part.TWO_FINGERS), radius = 1.1f, speed = 1f) {
        (it.indexTip + it.middleTip) * 0.5f + it.up * (it.size * 0.75f)
    },
    HandGesture.OPEN_PALM to DrawnSwords(random, newModel(Part.OPEN_PALM), radius = 1.5f, speed = 1.5f) { it.center },
    HandGesture.FIST to SwordRain(random, newModel(Part.FIST), List(RAIN) { newModel(Part.ONE_FINGER) })
)

private const val RAIN = 9
const val SWORD_MODELS = 4 + RAIN

private val JADE = LightColor(0.2f, 0.75f, 1f)
private val STEEL = LightColor(0.06f, 0.3f, 1f)

/** A sword that hovers above one fingertip and leaves a trail of light when it moves. */
private class FlyingSword(private val sword: EffectModel) : EffectForm {

    private val presence = Presence()
    private val trail = ArrayDeque<Vec3>()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (hand == null) {
            trail.clear()
            return sword.hide()
        }
        val glow = presence.glow
        val radius = hand.size * RADIUS * ease(glow)
        val center = hand.indexTip + hand.up * (radius * 1.15f + hand.size * 0.05f * sin(frame.time * 3f))
        trail.addFirst(center)
        while (trail.size > TRAIL_POINTS) trail.removeLast()
        lights.line(trail.mapIndexed { index, point ->
            val left = 1f - index / TRAIL_POINTS.toFloat()
            LinePoint(point.x, point.y, hand.size * 0.22f * left, JADE, 0.6f * left * glow, heat = 0.4f * left)
        })
        lights.spot(center.x, center.y, radius * 1.1f, STEEL, 0.4f * glow)
        lights.spot(hand.indexTip.x, hand.indexTip.y, hand.size * 0.2f, JADE, 0.8f * glow, heat = 0.5f)
        sword.showOn(hand, center, radius, glow, frame.time * 1.5f)
    }

    private companion object {
        /** In palm lengths. */
        const val RADIUS = 0.62f
        const val TRAIL_POINTS = 14
    }
}

/** Several swords that move as one, with sparks that fly off their blades. */
private class DrawnSwords(
    private val random: Random,
    private val swords: EffectModel,
    private val radius: Float,
    private val speed: Float,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val sparks = Particles(MAX_SPARKS)
    private val emitter = Emitter(SPARKS_PER_SECOND)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 1.5f, fall = 0.8f)
        sparks.draw(lights, brightness = 1.8f)
        val hand = presence.update(frame) ?: return swords.hide()
        val center = place(hand)
        val size = hand.size * radius * ease(presence.glow)
        lights.spot(center.x, center.y, size * 1.2f, STEEL, 0.4f * presence.glow)
        lights.spot(center.x, center.y, size * 0.3f, JADE, 0.6f * presence.glow, heat = 0.4f)
        swords.showOn(hand, center, size, presence.glow, frame.time * speed)
        if (frame.hand == null) return
        repeat(emitter.count(frame.step)) {
            val way = direction(random.angle(), size)
            val at = center + way * random.nextFloat()
            sparks.add(
                at.x, at.y, way.x * 0.8f, way.y * 0.8f,
                radius = hand.size * (0.015f + 0.025f * random.nextFloat()),
                color = JADE, lifetime = 0.3f + 0.5f * random.nextFloat()
            )
        }
    }

    private companion object {
        const val MAX_SPARKS = 50
        const val SPARKS_PER_SECOND = 45f
    }
}

/** Swords that circle the fist faster and faster. Opening the hand makes it rain swords. */
private class SwordRain(
    private val random: Random,
    private val guard: EffectModel,
    private val swords: List<EffectModel>
) : ChargedForm(random, JADE to STEEL) {

    private class Fall(val x: Float, val start: Float)

    private val blast = Particles(BLAST_PARTICLES)
    private var falls = emptyList<Fall>()

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.25f - 0.15f * full) * glow
        lights.spot(hand.center.x, hand.center.y, radius * 1.2f, STEEL, (0.3f + 0.3f * full) * glow)
        lights.spot(hand.center.x, hand.center.y, radius * 0.4f * full, JADE, 0.6f * full * glow, heat = 0.3f)
        // Leans towards the viewer, so that the circle looks like one.
        val normal = (hand.normal - hand.up * LEAN).normalizedOrNull() ?: hand.normal
        guard.show(
            hand.center, hand.right, normal cross hand.right, normal, radius, brightness = 0.7f + 0.5f * full, phase
        )
    }

    override fun hideCharge() = guard.hide()

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        blast.burst(hand, BLAST_PARTICLES, speed = 7f, JADE to STEEL, random)
        falls = swords.indices.shuffled(random).mapIndexed { order, column ->
            Fall(
                x = frame.space.width * ((column + 0.2f + 0.6f * random.nextFloat()) / swords.size - 0.5f),
                start = 0.1f + 0.09f * order
            )
        }
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val length = hand.size * 0.7f
        val top = frame.space.height / 2 + length
        val speed = frame.space.height * 1.9f
        var isFalling = false
        falls.zip(swords) { fall, sword ->
            val y = top - speed * (age - fall.start).coerceAtLeast(0f)
            if (y < -top) return@zip sword.hide()
            isFalling = true
            if (age <= fall.start) return@zip sword.hide()
            val center = Vec3(fall.x, y, 0f)
            // Upside down, with the tip ahead.
            sword.show(
                center, Vec3(-1f, 0f, 0f), Vec3(0f, -1f, 0f), Vec3(0f, 0f, 1f), length, brightness = 1.2f, age * 4f
            )
            lights.line(List(STREAK_POINTS) { index ->
                val along = index / (STREAK_POINTS - 1f)
                LinePoint(
                    fall.x, y + length * (4.5f * along - 0.6f), hand.size * 0.12f * (1f - 0.7f * along),
                    JADE, 1.1f * (1f - along), heat = 0.5f * (1f - along)
                )
            })
        }
        if (!isFalling) swords.forEach(EffectModel::hide)
        return isFalling
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        blast.update(frame.step, drag = 2.2f)
        blast.draw(lights, brightness = 2f)
    }

    private companion object {
        const val LEAN = 0.4f
        const val BLAST_PARTICLES = 90
        const val STREAK_POINTS = 6
    }
}
