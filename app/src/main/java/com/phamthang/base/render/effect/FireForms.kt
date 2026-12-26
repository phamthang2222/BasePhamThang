package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Fire: a candle flame, two whips of fire, a fireball and a volcano. Their shapes come from Blender.
 * The fire around them is made of small lights that rise and cool down.
 *
 * @param newModel is called [FIRE_MODELS] times
 */
fun fireForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to CandleFlame(random, newModel(Part.ONE_FINGER)),
    HandGesture.TWO_FINGERS to CombinedForm(
        FireWhip(random, newModel(Part.TWO_FINGERS), lean = -0.6f) { it.indexTip },
        FireWhip(random, newModel(Part.TWO_FINGERS), lean = 0.6f) { it.middleTip }
    ),
    HandGesture.OPEN_PALM to Fireball(random, newModel(Part.OPEN_PALM)),
    HandGesture.FIST to Volcano(random, newModel(Part.FIST))
)

const val FIRE_MODELS = 5

private val FLAME = LightColor(1f, 0.42f, 0.06f)
private val EMBER = LightColor(1f, 0.08f, 0.01f)

/** Lights that rise and turn from yellow to red. */
private class Flames(private val random: Random, capacity: Int, perSecond: Float) {

    private val particles = Particles(capacity)
    private val emitter = Emitter(perSecond)

    fun update(step: Float, lights: LightBatch) {
        particles.update(step, drag = 1.2f, fall = -1.6f)
        particles.draw(lights, brightness = 1.1f, heat = 0.2f)
    }

    /** Lights a fire of the given [radius] around [center]. [size] is the length of the palm. */
    fun feed(center: Vec3, radius: Float, size: Float, step: Float, up: Vec3) = repeat(emitter.count(step)) {
        val angle = random.nextFloat() * TWO_PI
        val distance = radius * random.nextFloat()
        val rise = size * (0.3f + 0.7f * random.nextFloat())
        particles.add(
            center.x + cos(angle) * distance, center.y + sin(angle) * distance,
            up.x * rise, up.y * rise,
            radius = size * (0.07f + 0.1f * random.nextFloat()),
            color = FLAME, lifetime = 0.35f + 0.5f * random.nextFloat(), endColor = EMBER
        )
    }
}

/** A flame that stands on one fingertip. */
private class CandleFlame(random: Random, private val flame: EffectModel) : EffectForm {

    private val presence = Presence()
    private val flames = Flames(random, capacity = 60, perSecond = 45f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        flames.update(frame.step, lights)
        val hand = presence.update(frame) ?: return flame.hide()
        val flutter = 1f + 0.07f * sin(frame.time * 13f) + 0.05f * sin(frame.time * 21f)
        val radius = hand.size * RADIUS * ease(presence.glow) * flutter
        // Fire burns upwards, whichever way the finger points.
        val center = hand.indexTip + Vec3(0f, radius * 0.85f, 0f)
        lights.spot(center.x, center.y, radius * 1.6f, EMBER, 0.45f * presence.glow)
        lights.spot(center.x, center.y - radius * 0.35f, radius * 0.6f, FLAME, 0.8f * presence.glow, heat = 0.4f)
        flame.showFlat(center, radius, presence.glow, frame.time * 2f)
        if (frame.hand != null) flames.feed(center, radius * 0.3f, hand.size * 0.7f, frame.step, Vec3(0f, 1f, 0f))
    }

    private companion object {
        const val RADIUS = 0.55f
    }
}

/** A whip of fire that trails behind a fingertip. [lean] is how far it bends to the side at rest. */
private class FireWhip(
    private val random: Random,
    private val spiral: EffectModel,
    private val lean: Float,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence()
    private var joints = emptyList<Vec3>()
    private val embers = Particles(MAX_EMBERS)
    private val emberEmitter = Emitter(EMBERS_PER_SECOND)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        embers.update(frame.step, drag = 1f, fall = -0.8f)
        embers.draw(lights, brightness = 1.4f, heat = 0.6f)
        val hand = presence.update(frame)
        if (hand == null) {
            joints = emptyList()
            return spiral.hide()
        }
        swing(hand, frame)
        if (frame.hand != null) shedEmbers(hand.size, frame.step)
        drawWhip(hand.size, frame.time, lights)
        val handle = joints.first()
        lights.spot(handle.x, handle.y, hand.size * 0.35f, FLAME, 0.7f * presence.glow, heat = 0.5f)
        spiral.showOn(hand, handle + hand.up * (hand.size * 0.15f), hand.size * 0.26f * ease(presence.glow), presence.glow, frame.time * 2f)
    }

    /** Every joint follows the one before it, so the whip lags behind the hand. */
    private fun swing(hand: HandInSpace, frame: EffectFrame) {
        val length = hand.size * LENGTH / JOINTS
        val moved = ArrayList<Vec3>(JOINTS)
        moved += place(hand)
        for (index in 1 until JOINTS) {
            val before = moved.last()
            val old = joints.getOrNull(index) ?: before
            val sway = lean * (0.4f + index / JOINTS.toFloat()) + 0.7f * sin(frame.time * 5f - index * 0.45f + lean)
            val rest = hand.up * cos(sway) + hand.right * sin(sway)
            val direction = (old - before) * (1f / length) + rest * STIFFNESS
            moved += before + (direction.normalizedOrNull() ?: hand.up) * length
        }
        joints = moved
    }

    private fun shedEmbers(size: Float, step: Float) = repeat(emberEmitter.count(step)) {
        val joint = joints[random.nextInt(joints.size)]
        embers.add(
            joint.x, joint.y,
            (random.nextFloat() - 0.5f) * size, (random.nextFloat() - 0.2f) * size,
            radius = size * (0.02f + 0.03f * random.nextFloat()),
            color = FLAME, lifetime = 0.4f + 0.5f * random.nextFloat(), endColor = EMBER
        )
    }

    private fun drawWhip(size: Float, time: Float, lights: LightBatch) {
        fun points(width: Float, color: LightColor, brightness: Float, heat: Float) = joints.mapIndexed { index, joint ->
            val left = 1f - index / JOINTS.toFloat()
            val flutter = 1f + 0.3f * sin(time * 17f - index * 1.3f)
            LinePoint(
                joint.x, joint.y, size * width * (0.25f + 0.75f * left) * flutter, color,
                brightness * presence.glow * (0.3f + 0.7f * left), heat * left
            )
        }
        lights.line(points(0.26f, EMBER, brightness = 0.55f, heat = 0f))
        lights.line(points(0.11f, FLAME, brightness = 1f, heat = 0.15f))
        lights.line(points(0.03f, FLAME, brightness = 1.5f, heat = 0.9f))
    }

    private companion object {
        /** In palm lengths. */
        const val LENGTH = 2.4f
        const val JOINTS = 22

        /** How strongly the whip returns to its resting shape: 0 leaves it wherever it is dragged. */
        const val STIFFNESS = 0.35f
        const val MAX_EMBERS = 60
        const val EMBERS_PER_SECOND = 50f
    }
}

/** A ball of fire on the open palm. */
private class Fireball(random: Random, private val ball: EffectModel) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val flames = Flames(random, capacity = 130, perSecond = 150f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        flames.update(frame.step, lights)
        val hand = presence.update(frame) ?: return ball.hide()
        val glow = presence.glow
        val radius = hand.size * RADIUS * ease(glow) * (1f + 0.04f * sin(frame.time * 11f))
        val center = hand.center
        lights.spot(center.x, center.y, radius * 1.9f, EMBER, 0.45f * glow)
        lights.spot(center.x, center.y, radius * 0.95f, FLAME, 0.35f * glow)
        lights.spot(center.x, center.y, radius * 0.4f, FLAME, 1f * glow, heat = 0.7f)
        ball.showFlat(center, radius, glow, frame.time * 2f)
        if (frame.hand != null) flames.feed(center, radius * 0.9f, hand.size * 1.3f, frame.step, Vec3(0f, 1f, 0f))
    }

    private companion object {
        const val RADIUS = 0.95f
    }
}

/** A volcano that heats up over the fist. Opening the hand makes it erupt. */
private class Volcano(private val random: Random, private val mountain: EffectModel) :
    ChargedForm(random, FLAME to EMBER) {

    private val smoke = Flames(random, capacity = 70, perSecond = 70f)
    private val lava = Particles(MAX_LAVA)
    private val lavaEmitter = Emitter(LAVA_PER_SECOND)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * RADIUS * glow
        // It rumbles more and more.
        val center = hand.center + hand.right * (radius * 0.03f * full * sin(frame.time * 47f))
        val crater = center + hand.up * (radius * 0.5f)
        lights.spot(center.x, center.y, radius * 1.4f, EMBER, (0.25f + 0.25f * full) * glow)
        lights.spot(crater.x, crater.y, radius * (0.3f + 0.15f * full), FLAME, (0.5f + 0.6f * full) * glow, heat = 0.6f * full)
        // Leans towards the viewer a little, so that the crater can be seen.
        val normal = (hand.normal - hand.up * LEAN).normalizedOrNull() ?: hand.normal
        mountain.show(
            center, hand.right, normal cross hand.right, normal, radius, brightness = 0.6f + 0.7f * full, phase
        )
        smoke.feed(crater, radius * 0.22f, hand.size * (0.6f + full), frame.step, hand.up)
    }

    override fun hideCharge() = mountain.hide()

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) =
        lava.burst(hand, BURST, speed = 5f, FLAME to EMBER, random)

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / ERUPTION_SECONDS
        if (left <= 0f) return false
        repeat(lavaEmitter.count(frame.step)) {
            val spread = (random.nextFloat() - 0.5f) * 1.1f
            val speed = hand.size * (5f + 6f * random.nextFloat()) * (0.5f + 0.5f * left)
            val direction = hand.up * cos(spread) + hand.right * sin(spread)
            lava.add(
                hand.center.x, hand.center.y, direction.x * speed, direction.y * speed,
                radius = hand.size * (0.05f + 0.09f * random.nextFloat()),
                color = FLAME, lifetime = 0.7f + 0.8f * random.nextFloat(), endColor = EMBER
            )
        }
        // The column of fire that carries the lava.
        val height = hand.size * 4f * (1f - left * left)
        for ((width, color) in listOf(0.5f to EMBER, 0.2f to FLAME)) {
            lights.line(List(COLUMN_POINTS) { index ->
                val along = index / (COLUMN_POINTS - 1f)
                val sway = 0.12f * sin(along * 7f - frame.time * 16f) * along
                val point = hand.center + hand.up * (height * along) + hand.right * (hand.size * sway)
                LinePoint(
                    point.x, point.y, hand.size * width * (0.5f + 0.9f * along), color,
                    1.3f * left * sin(PI.toFloat() * (0.15f + 0.85f * along)), heat = 0.4f * (1f - along)
                )
            })
        }
        return true
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        smoke.update(frame.step, lights)
        lava.update(frame.step, drag = 0.5f, fall = 3.2f)
        lava.draw(lights, brightness = 1.8f, heat = 0.6f)
    }

    private companion object {
        const val RADIUS = 1.15f
        const val LEAN = 0.35f
        const val MAX_LAVA = 260
        const val BURST = 60
        const val LAVA_PER_SECOND = 240f
        const val ERUPTION_SECONDS = 1.1f
        const val COLUMN_POINTS = 16
    }
}
