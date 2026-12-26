package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Dragons: a small one that winds around a finger, two that fight for a pearl, one that chases a
 * pearl around the palm and breathes fire, and an egg from which a great one hatches.
 *
 * The dragons come from Blender with a spine of bones. The code lays that spine along a path, so a
 * dragon slithers after its own head and trails behind a hand that moves.
 *
 * @param newModel is called [DRAGON_MODELS] times
 */
fun dragonForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FingerDragon(
        random, newModel("${Part.ONE_FINGER}_red"), newModel("${Part.ONE_FINGER}_occluder")
    ),
    HandGesture.TWO_FINGERS to DragonDuel(
        random, listOf(newModel("${Part.TWO_FINGERS}_red"), newModel("${Part.TWO_FINGERS}_jade")),
        newModel("${Part.TWO_FINGERS}_pearl")
    ),
    HandGesture.OPEN_PALM to PearlChase(
        random, newModel("${Part.OPEN_PALM}_dragon"), newModel("${Part.OPEN_PALM}_pearl")
    ),
    HandGesture.FIST to DragonEgg(random, newModel("${Part.FIST}_egg"), newModel("${Part.FIST}_dragon"))
)

const val DRAGON_MODELS = 9

private val GOLD = LightColor(1f, 0.5f, 0.08f)
private val CRIMSON = LightColor(1f, 0.07f, 0.02f)
private val JADE = LightColor(0.1f, 1f, 0.6f)

/** Sparks that rise from a dragon. */
private class Embers(private val random: Random) {

    private val embers = Particles(MAX_EMBERS)
    private val emitter = Emitter(EMBERS_PER_SECOND)

    fun update(step: Float, lights: LightBatch) {
        embers.update(step, drag = 1.2f, fall = -0.6f)
        embers.draw(lights, brightness = 1.4f, heat = 0.5f)
    }

    fun feed(center: Vec3, radius: Float, size: Float, step: Float) = repeat(emitter.count(step)) {
        val at = center.onScreen() + direction(random.angle(), radius * random.nextFloat())
        val speed = direction(random.angle(), size * 0.4f)
        embers.add(
            at.x, at.y, speed.x, speed.y, radius = size * (0.015f + 0.03f * random.nextFloat()),
            color = GOLD, lifetime = 0.5f + 0.7f * random.nextFloat(), endColor = CRIMSON
        )
    }

    private companion object {
        const val MAX_EMBERS = 70
        const val EMBERS_PER_SECOND = 45f
    }
}

/** Fire that shoots out of a dragon's mouth. */
private class FireBreath(private val random: Random) {

    private val flames = Particles(MAX_FLAMES)
    private val emitter = Emitter(FLAMES_PER_SECOND)

    fun update(step: Float, lights: LightBatch) {
        flames.update(step, drag = 1.6f, fall = -0.5f)
        flames.draw(lights, brightness = 0.42f, heat = 0.08f)
    }

    /** @param size size of the dragon */
    fun blow(head: Joint, size: Float, step: Float) {
        val nearness = head.position.nearness
        val from = head.mouth(size)
        repeat(emitter.count(step)) {
            val spread = (random.nextFloat() - 0.5f) * 0.4f
            val way = head.forward + head.back * (spread - 0.12f)
            val speed = size * nearness * (1.7f + 1.9f * random.nextFloat())
            flames.add(
                from.x, from.y, way.x * speed, way.y * speed,
                radius = size * nearness * (0.04f + 0.06f * random.nextFloat()),
                color = GOLD, lifetime = 0.3f + 0.45f * random.nextFloat(), endColor = CRIMSON
            )
        }
    }

    private companion object {
        const val MAX_FLAMES = 170
        const val FLAMES_PER_SECOND = 230f
    }
}

/** The place in front of the teeth, as seen on the screen. */
private fun Joint.mouth(size: Float) = (position + forward * (size * 0.2f) - back * (size * 0.03f)).onScreen()

/** Two long whiskers that stream back from the nose and wave. */
private fun LightBatch.whiskers(head: Joint, size: Float, time: Float, color: LightColor, brightness: Float) {
    for (side in listOf(-1f, 1f)) {
        line(List(WHISKER_POINTS) { index ->
            val along = index / (WHISKER_POINTS - 1f)
            val wave = 0.07f * sin(time * 6f - along * 5f + side) * along
            val point = head.position + head.forward * (size * (0.19f - 0.42f * along)) +
                head.back * (size * (0.03f + side * 0.16f * sin(along * 2.2f) + wave))
            val at = point.onScreen()
            LinePoint(at.x, at.y, size * 0.011f * (1.2f - along), color, brightness * (1.2f - along), heat = 0.3f)
        })
    }
}

private const val WHISKER_POINTS = 12

/** A small dragon that winds around the index finger and looks out over its tip. */
private class FingerDragon(
    random: Random,
    private val dragon: EffectModel,
    /** Stands in for the finger: it is black, so the camera image shows, and hides what is behind it. */
    private val finger: EffectModel
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.5f, fadeOutSeconds = 0.25f)
    private val embers = Embers(random)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        embers.update(frame.step, lights)
        val hand = presence.update(frame)
        if (hand == null) {
            dragon.hide()
            return finger.hide()
        }
        val growth = ease(presence.glow)
        val along = (hand.indexTip - hand.indexBase).normalizedOrNull() ?: hand.up
        val across = along cross TOWARDS_VIEWER
        val length = maxOf((hand.indexTip - hand.indexBase).length, hand.size * 0.5f)

        val path = Curve(List(PATH_POINTS) { index ->
            val used = 1f - index / (PATH_POINTS - 1f)
            val coil = minOf(1f, used / COILED)
            val neck = ((used - COILED) / (1f - COILED)).coerceAtLeast(0f)
            val angle = frame.time * TURN_SPEED + TWO_PI * (TURNS * coil + 0.3f * neck)
            val radius = hand.size * (0.2f + 0.24f * neck * neck)
            val height = length * 0.92f * (coil - 1f) + hand.size * (0.06f + 0.5f * sin(neck * PI.toFloat() / 2))
            hand.indexTip + along * height + across * (cos(angle) * radius) + TOWARDS_VIEWER * (sin(angle) * radius)
        })
        val size = hand.size * SIZE * growth
        val spine = path.spine(size) { point ->
            val height = (point - hand.indexTip) dot along
            point - hand.indexTip - along * (height - maxOf(0f, height) * 0.5f)
        }
        val head = spine(0f)
        lights.spot(hand.indexTip.x, hand.indexTip.y, hand.size * 0.9f, CRIMSON, 0.3f * presence.glow)
        dragon.showAlong(size, presence.glow, spine)
        finger.show(hand.indexTip, across, along, TOWARDS_VIEWER, hand.size, brightness = 1f, phase = 0f)
        lights.whiskers(head, size, frame.time, GOLD, 0.7f * presence.glow)
        if (frame.hand != null) embers.feed(hand.indexTip, hand.size * 0.4f, hand.size * 0.8f, frame.step)
    }

    private companion object {
        val TOWARDS_VIEWER = Vec3(0f, 0f, 1f)
        const val PATH_POINTS = 90

        /** Size of the dragon in palm lengths. Its body is about 1.7 times as long. */
        const val SIZE = 1.8f
        const val TURNS = 1.7f

        /** The part of the path that winds around the finger. The rest is the neck. */
        const val COILED = 0.72f
        const val TURN_SPEED = 1.1f
    }
}

/** A red and a jade dragon that climb around each other to reach a pearl above two fingers. */
private class DragonDuel(
    random: Random,
    private val dragons: List<EffectModel>,
    private val pearl: EffectModel
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.6f, fadeOutSeconds = 0.25f)
    private val embers = Embers(random)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        embers.update(frame.step, lights)
        val hand = presence.update(frame)
        if (hand == null) {
            dragons.forEach(EffectModel::hide)
            return pearl.hide()
        }
        val growth = ease(presence.glow)
        val unit = hand.size * SCALE
        val foot = (hand.indexTip + hand.middleTip) * 0.5f
        val up = Vec3(hand.up.x, hand.up.y, 0f).normalizedOrNull() ?: Vec3(0f, 1f, 0f)
        val across = up cross TOWARDS_VIEWER
        val prize = foot + up * (unit * (PEARL_HEIGHT + 0.05f * sin(frame.time * 3f)))

        lights.spot(prize.x, prize.y, unit * 0.9f, GOLD, 0.45f * presence.glow)
        lights.spot(prize.x, prize.y, unit * 0.3f, GOLD, 0.9f * presence.glow, heat = 0.8f)
        pearl.showFlat(prize, unit * 0.2f * growth, presence.glow, frame.time * 2f)
        dragons.forEachIndexed { index, dragon ->
            val path = Curve(List(PATH_POINTS) { point ->
                climb(1f - point / (PATH_POINTS - 1f), frame.time * TURN_SPEED + index * PI.toFloat())
                    .let { foot + across * (it.x * unit) + up * (it.y * unit) + TOWARDS_VIEWER * (it.z * unit) }
            })
            val size = unit * SIZE * growth
            val spine = path.spine(size) { point ->
                val height = (point - foot) dot up
                // Backs point outwards, and upwards where the heads bend over to the pearl.
                point - foot - up * (height - unit * maxOf(0f, height / unit - 1f))
            }
            dragon.showAlong(size, presence.glow, spine)
            lights.whiskers(spine(0f), size, frame.time + index, if (index == 0) GOLD else JADE, 0.7f * presence.glow)
        }
        if (frame.hand != null) embers.feed(prize, unit * 0.5f, hand.size, frame.step)
    }

    /** A place on the way up: x and z around the middle, y above the fingertips. */
    private fun climb(used: Float, turn: Float): Vec3 {
        val coil = minOf(1f, used / COILED)
        val neck = ((used - COILED) / (1f - COILED)).coerceAtLeast(0f)
        val angle = turn + TWO_PI * (TURNS * coil + 0.08f * neck)
        val radius = 0.26f + 0.52f * sin(PI.toFloat() * 0.72f * neck)
        val height = -0.05f + coil + 0.65f * sin(PI.toFloat() / 2 * neck)
        return Vec3(cos(angle) * radius, height, sin(angle) * radius)
    }

    private companion object {
        val TOWARDS_VIEWER = Vec3(0f, 0f, 1f)
        const val PATH_POINTS = 90
        const val SCALE = 0.85f
        const val SIZE = 2.05f
        const val PEARL_HEIGHT = 1.6f
        const val TURNS = 1.15f
        const val COILED = 0.62f
        const val TURN_SPEED = 1.2f
    }
}

/** A dragon that chases a pearl around the palm and breathes fire now and then. */
private class PearlChase(
    random: Random,
    private val dragon: EffectModel,
    private val pearl: EffectModel
) : EffectForm {

    private class Moment(val time: Float, val center: Vec3)

    private val presence = Presence(fadeInSeconds = 0.7f, fadeOutSeconds = 0.3f)
    private val embers = Embers(random)
    private val breath = FireBreath(random)

    /** Where the hand has been, newest first. The body flies through it, so it trails behind. */
    private val past = ArrayDeque<Moment>()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        embers.update(frame.step, lights)
        breath.update(frame.step, lights)
        val hand = presence.update(frame)
        if (hand == null) {
            past.clear()
            dragon.hide()
            return pearl.hide()
        }
        past.addFirst(Moment(frame.time, hand.center))
        while (past.last().time < frame.time - PATH_POINTS * PATH_STEP) past.removeLast()

        val glow = presence.glow
        val growth = ease(glow)
        drawPearl(hand, frame.time, lights)

        var newest = 0
        val path = Curve(List(PATH_POINTS) { index ->
            val time = frame.time - index * PATH_STEP
            while (newest < past.lastIndex && past[newest].time > time) newest++
            past[newest].center + orbit(time, hand) * (hand.size * (0.3f + 0.7f * growth))
        })
        val size = hand.size * SIZE * growth
        val spine = path.spine(size) { it - hand.center }
        val head = spine(0f)
        val at = head.position.onScreen()
        lights.spot(at.x, at.y, size * 0.45f, CRIMSON, 0.4f * glow)
        dragon.showAlong(size, glow, spine)
        lights.whiskers(head, size, frame.time, GOLD, 0.8f * glow)
        if (frame.hand == null) return
        embers.feed(head.position, size * 0.3f, hand.size, frame.step)
        if (frame.time.mod(BREATH_EVERY) < BREATH_SECONDS && glow == 1f) breath.blow(head, size, frame.step)
    }

    /** The way around the palm, in palm lengths. It never closes, so no two rounds are the same. */
    private fun orbit(time: Float, hand: HandInSpace): Vec3 {
        val angle = time * TURN_SPEED
        val radius = 1.12f + 0.15f * sin(angle * 2.6f) + 0.05f * sin(angle * 8f)
        return hand.right * (cos(angle) * radius) + hand.up * (sin(angle) * radius) +
            Vec3(0f, 0f, 0.35f * sin(angle * 1.7f))
    }

    private fun drawPearl(hand: HandInSpace, time: Float, lights: LightBatch) {
        val glow = presence.glow
        val pulse = 1f + 0.08f * sin(time * 5f)
        val center = hand.center
        lights.spot(center.x, center.y, hand.size * 1.5f, CRIMSON, 0.3f * glow)
        lights.spot(center.x, center.y, hand.size * 0.8f * pulse, GOLD, 0.5f * glow)
        lights.spot(center.x, center.y, hand.size * 0.3f * pulse, GOLD, 1f * glow, heat = 0.8f)
        pearl.showFlat(center, hand.size * 0.24f * ease(glow) * pulse, glow, time * 2f)
    }

    private companion object {
        const val PATH_POINTS = 80
        const val PATH_STEP = 0.045f
        const val SIZE = 2.7f
        const val TURN_SPEED = 1.9f
        const val BREATH_EVERY = 3f
        const val BREATH_SECONDS = 0.9f
    }
}

/** An egg that glows and trembles in the fist. Opening the hand lets a great dragon out. */
private class DragonEgg(
    private val random: Random,
    private val egg: EffectModel,
    private val dragon: EffectModel
) : ChargedForm(random, GOLD to CRIMSON, keepsStage = true) {

    private val embers = Embers(random)
    private val breath = FireBreath(random)
    private val shells = Particles(SHELLS)

    /** The way that the dragon flies, from the hand to beyond the edge of the screen. */
    private var route = emptyList<Vec3>()

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.95f + 0.2f * full) * glow
        val tremble = hand.right * (hand.size * 0.05f * full * sin(frame.time * 41f))
        val center = hand.center + tremble
        lights.spot(center.x, center.y, radius * 1.5f, CRIMSON, (0.3f + 0.3f * full) * glow)
        // Light breaks out of the shell.
        for (ray in 0 until RAYS) {
            val angle = ray * TWO_PI / RAYS + phase * 0.25f
            val flicker = 0.6f + 0.4f * sin(frame.time * 9f + ray * 2.3f)
            val length = radius * (0.6f + 1.1f * full * flicker)
            val middle = center + direction(angle, length)
            lights.streak(middle.x, middle.y, length, radius * 0.09f, angle, GOLD, 0.8f * full * flicker * glow, heat = 0.4f)
        }
        egg.showOn(hand, center, radius, brightness = 0.7f + 0.6f * full, phase * 0.6f)
        if (frame.hand != null) embers.feed(center, radius, hand.size, frame.step)
    }

    override fun hideCharge() = egg.hide()

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        shells.burst(hand, SHELLS, speed = 6f, GOLD to CRIMSON, random)
        // Fly away from the nearer edge first.
        val side = if (hand.center.x > 0f) -1f else 1f
        val stops = ROUTE.map { Vec3(it.x * side * frame.space.width, it.y * frame.space.height, it.z) }
        route = Curve.smooth(listOf(hand.center, hand.center + hand.up * (hand.size * 1.2f)) + stops, steps = 12)
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val used = age / FLIGHT_SECONDS
        if (used >= 1f) {
            dragon.hide()
            return false
        }
        val flown = (used * (route.size - 1)).coerceAtLeast(0.01f)
        val last = flown.toInt()
        val head = route[last] + (route[last + 1] - route[last]) * (flown - last)
        val size = minOf(hand.size * 3.6f, frame.space.height * 0.55f)
        val spine = Curve(listOf(head) + route.subList(0, last + 1).asReversed())
            .spine(size) { it - Vec3(0f, frame.space.height * 0.12f, it.z - 0.2f) }
        val joint = spine(0f)
        val at = joint.position.onScreen()
        lights.spot(at.x, at.y, size * 0.7f, CRIMSON, 0.45f)
        dragon.showAlong(size, brightness = 0.7f, spine)
        lights.whiskers(joint, size, frame.time, GOLD, 0.9f)
        embers.feed(joint.position, size * 0.35f, hand.size * 1.4f, frame.step)
        if (used in BREATH) breath.blow(joint, size, frame.step)
        return true
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        embers.update(frame.step, lights)
        breath.update(frame.step, lights)
        shells.update(frame.step, drag = 1.8f, fall = 2f)
        shells.draw(lights, brightness = 2f)
    }

    private companion object {
        const val SHELLS = 120
        const val RAYS = 14
        const val FLIGHT_SECONDS = 3.6f
        val BREATH = 0.42f..0.68f

        /** Once around the screen and towards the viewer. x and y are relative to the visible area. */
        val ROUTE = listOf(
            Vec3(0.34f, 0.3f, 0.2f), Vec3(0f, 0.38f, 0.6f), Vec3(-0.32f, 0.2f, 1f), Vec3(-0.24f, -0.1f, 1.5f),
            Vec3(0.1f, -0.2f, 1.7f), Vec3(0.3f, 0.02f, 1.4f), Vec3(0.16f, 0.3f, 0.9f), Vec3(-0.2f, 0.62f, 0.5f),
            Vec3(-0.5f, 1.1f, 0.2f), Vec3(-0.6f, 1.7f, 0f)
        )
    }
}
