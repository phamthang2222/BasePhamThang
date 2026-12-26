package com.phamthang.base.domain.hand

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HandsTrackerTest {

    private val tracker = HandsTracker()
    private var time = 1_000L

    /** An upright hand, either open or closed. Its palm is a fifth of the image high. */
    private fun hand(x: Float, isOpen: Boolean = true, y: Float = 0.6f): HandObservation {
        val points = MutableList(HandPoint.COUNT) { Vec3(x, y, 0f) }
        HandPoint.FINGERS.forEachIndexed { finger, base ->
            val fingerX = x + (finger - 1.5f) * 0.04f
            for (joint in 0..3) {
                val away = if (isOpen) joint * 0.06f else listOf(0f, 0f, -0.05f, -0.08f)[joint]
                val depth = if (isOpen || joint == 0) 0f else -0.08f
                points[base + joint] = Vec3(fingerX, y - 0.2f - away, depth)
            }
        }
        return HandObservation(points)
    }

    private fun feed(vararg hands: HandObservation): List<HandPose?> {
        time += 33
        return tracker.update(hands.toList(), IMAGE_ASPECT, IMAGE_ASPECT, time)
    }

    private fun settle(vararg hands: HandObservation): List<HandPose?> {
        repeat(19) { feed(*hands) }
        return feed(*hands)
    }

    @Test
    fun `gives each hand its own gesture`() {
        val poses = settle(hand(0.25f), hand(0.75f, isOpen = false))
        assertEquals(listOf(HandGesture.OPEN_PALM, HandGesture.FIST), poses.map { it?.gesture })
    }

    @Test
    fun `leaves a place empty for the hand that is not there`() {
        val poses = settle(hand(0.5f))
        assertNotNull(poses[0])
        assertNull(poses[1])
    }

    @Test
    fun `keeps the hands apart when the detector swaps them`() {
        val left = hand(0.25f)
        val right = hand(0.75f, isOpen = false)
        settle(left, right)
        repeat(10) { frame ->
            val poses = if (frame % 2 == 0) feed(right, left) else feed(left, right)
            assertEquals(0.25f, requireNotNull(poses[0]).center.x, 0.01f)
            assertEquals(0.75f, requireNotNull(poses[1]).center.x, 0.01f)
        }
    }

    @Test
    fun `a hand keeps its place when the other one leaves`() {
        val right = hand(0.75f)
        settle(hand(0.25f), right)
        val poses = settle(right)
        assertNull(poses[0])
        assertEquals(0.75f, requireNotNull(poses[1]).center.x, 0.01f)
    }

    @Test
    fun `a second hand does not disturb the first`() {
        settle(hand(0.25f))
        val poses = feed(hand(0.75f), hand(0.25f))
        assertEquals(0.25f, requireNotNull(poses[0]).center.x, 0.01f)
        assertNotNull(settle(hand(0.75f), hand(0.25f))[1])
    }

    @Test
    fun `follows both hands while they move`() {
        settle(hand(0.2f), hand(0.8f))
        var poses = emptyList<HandPose?>()
        for (frame in 1..15) poses = feed(hand(0.8f - frame * 0.01f), hand(0.2f + frame * 0.01f))
        assertEquals(0.35f, requireNotNull(poses[0]).center.x, 0.03f)
        assertEquals(0.65f, requireNotNull(poses[1]).center.x, 0.03f)
    }

    @Test
    fun `counts a hand that was found twice only once`() {
        val poses = settle(hand(0.5f), hand(0.51f))
        assertNotNull(poses[0])
        assertNull(poses[1])
    }

    private companion object {
        const val IMAGE_ASPECT = 9f / 16f
    }
}
