package com.phamthang.base.domain.hand

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class HandTrackerTest {

    private val tracker = HandTracker()
    private var time = 1_000L

    /** An upright hand facing the camera: 10 cm from the wrist to the middle finger. */
    private fun hand(
        bends: List<Float> = OPEN,
        centerX: Float = 0.5f,
        centerY: Float = 0.5f,
        metresToImage: Float = 2f,
        turn: (Vec3) -> Vec3 = { it }
    ): HandObservation {
        val points = MutableList(HandPoint.COUNT) { Vec3(0f, 0f, 0f) }
        listOf(-0.03f, -0.01f, 0.01f, 0.03f).forEachIndexed { finger, x ->
            val base = HandPoint.FINGERS[finger]
            var joint = Vec3(x, -0.1f, 0f)
            points[base] = joint
            for (bone in 1..3) {
                val angle = bends[finger] * bone
                joint += Vec3(0f, -cos(angle) * 0.03f, -sin(angle) * 0.03f)
                points[base + bone] = joint
            }
        }
        val turned = points.map(turn)
        val middle = (listOf(HandPoint.WRIST) + HandPoint.FINGERS)
            .fold(Vec3(0f, 0f, 0f)) { sum, index -> sum + turned[index] } * 0.2f
        return HandObservation(turned.map {
            Vec3(
                centerX + (it.x - middle.x) * metresToImage / IMAGE_ASPECT,
                centerY + (it.y - middle.y) * metresToImage,
                it.z * metresToImage / IMAGE_ASPECT
            )
        })
    }

    private fun feed(hand: HandObservation?, viewAspect: Float = IMAGE_ASPECT): HandPose? {
        time += 33
        return tracker.update(hand, IMAGE_ASPECT, viewAspect, time)
    }

    private fun settle(hand: HandObservation, viewAspect: Float = IMAGE_ASPECT): HandPose {
        repeat(59) { feed(hand, viewAspect) }
        return requireNotNull(feed(hand, viewAspect))
    }

    private fun rollBy(degrees: Double): (Vec3) -> Vec3 {
        val c = cos(Math.toRadians(degrees)).toFloat()
        val s = sin(Math.toRadians(degrees)).toFloat()
        return { Vec3(it.x * c - it.y * s, it.x * s + it.y * c, it.z) }
    }

    private fun yawBy(degrees: Double): (Vec3) -> Vec3 {
        val c = cos(Math.toRadians(degrees)).toFloat()
        val s = sin(Math.toRadians(degrees)).toFloat()
        return { Vec3(it.x * c + it.z * s, it.y, -it.x * s + it.z * c) }
    }

    @Test
    fun `tells the gestures apart`() {
        val gestures = mapOf(
            listOf(0f, BENT, BENT, BENT) to HandGesture.ONE_FINGER,
            listOf(0f, 0f, BENT, BENT) to HandGesture.TWO_FINGERS,
            OPEN to HandGesture.OPEN_PALM,
            FIST to HandGesture.FIST
        )
        for ((bends, gesture) in gestures) {
            assertEquals(gesture, settle(hand(bends)).gesture)
        }
    }

    @Test
    fun `shows nothing for other fingers`() {
        repeat(20) { assertNull(feed(hand(listOf(BENT, BENT, 0f, 0f)))) }
    }

    @Test
    fun `ignores gestures that only flash by`() {
        settle(hand(FIST))
        // A hand that opens passes through other gestures on the way.
        assertEquals(HandGesture.FIST, feed(hand(listOf(0f, BENT, BENT, BENT)))?.gesture)
        assertEquals(HandGesture.FIST, feed(hand(listOf(0f, 0f, BENT, BENT)))?.gesture)
        assertEquals(HandGesture.FIST, feed(hand(listOf(0f, 0f, 0f, BENT)))?.gesture)
        repeat(3) { feed(hand(OPEN)) }
        assertEquals(HandGesture.OPEN_PALM, feed(hand(OPEN))?.gesture)
    }

    @Test
    fun `keeps a gesture while a finger wavers`() {
        settle(hand(OPEN))
        repeat(20) { frame ->
            val little = if (frame % 2 == 0) 0.4f else 0f
            assertEquals(HandGesture.OPEN_PALM, feed(hand(listOf(0f, 0f, 0f, little)))?.gesture)
        }
    }

    @Test
    fun `finds the fingertips`() {
        val pose = settle(hand(centerX = 0.5f, centerY = 0.5f))
        // The tips are 19 cm above the wrist and the centre of the palm is 8 cm above it.
        assertEquals(0.5f - 0.11f * 2, pose.indexTip.y, 0.001f)
        assertEquals(0.5f - 0.03f * 2 / IMAGE_ASPECT, pose.indexTip.x, 0.001f)
        assertEquals(0.5f - 0.01f * 2 / IMAGE_ASPECT, pose.middleTip.x, 0.001f)
    }

    @Test
    fun `follows an open palm`() {
        val pose = settle(hand(centerX = 0.3f, centerY = 0.6f))
        assertEquals(0.3f, pose.center.x, 0.001f)
        assertEquals(0.6f, pose.center.y, 0.001f)
        assertEquals(1f, pose.up.y, 0.02f)
        assertEquals(1f, pose.normal.z, 0.02f)
        assertEquals(0.2f, pose.size, 0.01f)
    }

    @Test
    fun `recognises an open palm at any angle`() {
        for (degrees in listOf(45.0, 90.0, 180.0, 270.0)) {
            tracker.reset()
            assertNotNull("$degrees", settle(hand(turn = rollBy(degrees))))
        }
    }

    @Test
    fun `points up along a tilted hand`() {
        val pose = settle(hand(turn = rollBy(90.0)))
        // A quarter turn clockwise on screen: the fingers point right.
        // The middle finger sits 1 cm beside the wrist, so not exactly.
        assertEquals(1f, pose.up.x, 0.02f)
        assertEquals(0.1f, pose.up.y, 0.02f)
    }

    @Test
    fun `turning the palm sideways turns the pose but keeps its size`() {
        val pose = settle(hand(turn = yawBy(50.0)))
        assertEquals(cos(Math.toRadians(50.0)).toFloat(), pose.normal.z, 0.03f)
        assertEquals(0.2f, pose.size, 0.02f)
        assertEquals(0f, pose.normal dot pose.up, 0.001f)
    }

    @Test
    fun `accounts for the sides that the view crops`() {
        val pose = settle(hand(centerX = 0.3f, centerY = 0.6f), viewAspect = 9f / 20f)
        assertEquals(0.5f - 0.2f / 0.8f, pose.center.x, 0.001f)
        assertEquals(0.6f, pose.center.y, 0.001f)
        assertEquals(0.2f, pose.size, 0.01f)
    }

    @Test
    fun `accounts for the top and bottom that the view crops`() {
        val pose = settle(hand(centerX = 0.3f, centerY = 0.6f), viewAspect = 9f / 12f)
        assertEquals(0.3f, pose.center.x, 0.001f)
        assertEquals(0.5f + 0.1f / 0.75f, pose.center.y, 0.001f)
    }

    @Test
    fun `turns into a fist as soon as the hand closes`() {
        settle(hand())
        repeat(3) { feed(hand(FIST)) }
        assertEquals(HandGesture.FIST, feed(hand(FIST))?.gesture)
    }

    @Test
    fun `survives a short dropout but not a long one`() {
        settle(hand())
        assertNotNull(feed(null))
        repeat(10) { feed(null) }
        assertNull(feed(null))
    }

    @Test
    fun `calms a shaking palm and keeps up with a moving one`() {
        settle(hand())
        val shaking = (0 until 30).map { frame ->
            requireNotNull(feed(hand(centerX = 0.5f + if (frame % 2 == 0) 0.004f else -0.004f))).center.x
        }.takeLast(10)
        assertTrue(shaking.max() - shaking.min() < 0.005f)

        var worstLag = 0f
        for (frame in 1..15) {
            val x = 0.5f + frame * 0.02f
            worstLag = maxOf(worstLag, abs(x - requireNotNull(feed(hand(centerX = x))).center.x))
        }
        assertTrue("lag $worstLag", worstLag < 0.03f)
    }

    private companion object {
        const val BENT = 1.2f
        val OPEN = listOf(0f, 0f, 0f, 0f)
        val FIST = listOf(BENT, BENT, BENT, BENT)
        const val IMAGE_ASPECT = 9f / 16f
    }
}
