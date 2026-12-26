package com.phamthang.base.domain.hand

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class PalmTrackerTest {

    private val tracker = PalmTracker()
    private var time = 1_000L

    /** An upright hand facing the camera: 10 cm from the wrist to the middle finger. */
    private fun hand(
        bend: Float = 0f,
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
                val angle = bend * bone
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

    private fun feed(hand: HandObservation?, viewAspect: Float = IMAGE_ASPECT): PalmPose? {
        time += 33
        return tracker.update(hand, IMAGE_ASPECT, viewAspect, time)
    }

    private fun settle(hand: HandObservation, viewAspect: Float = IMAGE_ASPECT): PalmPose {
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
    fun `shows nothing for a fist`() {
        repeat(5) { assertNull(feed(hand(bend = 1.2f))) }
    }

    @Test
    fun `follows an open palm`() {
        val pose = settle(hand(centerX = 0.3f, centerY = 0.6f))
        assertEquals(0.3f, pose.centerX, 0.001f)
        assertEquals(0.6f, pose.centerY, 0.001f)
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
        assertEquals(0.5f - 0.2f / 0.8f, pose.centerX, 0.001f)
        assertEquals(0.6f, pose.centerY, 0.001f)
        assertEquals(0.2f, pose.size, 0.01f)
    }

    @Test
    fun `accounts for the top and bottom that the view crops`() {
        val pose = settle(hand(centerX = 0.3f, centerY = 0.6f), viewAspect = 9f / 12f)
        assertEquals(0.3f, pose.centerX, 0.001f)
        assertEquals(0.5f + 0.1f / 0.75f, pose.centerY, 0.001f)
    }

    @Test
    fun `hides as soon as the hand closes`() {
        settle(hand())
        assertNull(feed(hand(bend = 1.2f)))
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
            requireNotNull(feed(hand(centerX = 0.5f + if (frame % 2 == 0) 0.004f else -0.004f))).centerX
        }.takeLast(10)
        assertTrue(shaking.max() - shaking.min() < 0.005f)

        var worstLag = 0f
        for (frame in 1..15) {
            val x = 0.5f + frame * 0.02f
            worstLag = maxOf(worstLag, abs(x - requireNotNull(feed(hand(centerX = x))).centerX))
        }
        assertTrue("lag $worstLag", worstLag < 0.03f)
    }

    private companion object {
        const val IMAGE_ASPECT = 9f / 16f
    }
}
