package com.phamthang.base.domain.hand

import javax.inject.Inject

/**
 * Turns raw hand detections into a steady [PalmPose], or null while there is no open palm.
 *
 * Not thread-safe: call it from one thread.
 */
class PalmTracker @Inject constructor() {

    private val centerX = OneEuroFilter(POSITION_CUTOFF, POSITION_BETA)
    private val centerY = OneEuroFilter(POSITION_CUTOFF, POSITION_BETA)
    private val size = OneEuroFilter(SIZE_CUTOFF, SIZE_BETA)
    private val direction = List(6) { OneEuroFilter(DIRECTION_CUTOFF, DIRECTION_BETA) }

    private var isOpen = false
    private var openFrames = 0
    private var pose: PalmPose? = null
    private var lastSeenMillis = 0L
    private var lastUpdateMillis = 0L

    /**
     * @param hand the hand in this camera frame, if one was found
     * @param imageAspect width divided by height of the upright camera image
     * @param viewAspect width divided by height of the view, which shows the centre of the image
     */
    fun update(hand: HandObservation?, imageAspect: Float, viewAspect: Float, timeMillis: Long): PalmPose? {
        if (hand == null) {
            // Detection drops out for a frame or two now and then. Do not flicker with it.
            if (timeMillis - lastSeenMillis > HOLD_MILLIS) reset()
            return pose
        }
        lastSeenMillis = timeMillis
        // Right, up and towards the viewer, all in units of the image height.
        val points = hand.points.map { Vec3(it.x * imageAspect, -it.y, -it.z * imageAspect) }
        if (!updateOpenState(points)) {
            clearPose()
            return null
        }
        val raw = measure(hand, points, imageAspect, viewAspect) ?: return pose
        val seconds = (timeMillis - lastUpdateMillis).coerceIn(0L, MAX_STEP_MILLIS) / 1000f
        lastUpdateMillis = timeMillis
        return smooth(raw, seconds).also { pose = it }
    }

    fun reset() {
        isOpen = false
        openFrames = 0
        clearPose()
    }

    private fun clearPose() {
        pose = null
        centerX.reset()
        centerY.reset()
        size.reset()
        direction.forEach(OneEuroFilter::reset)
    }

    /** Needs more straight fingers to open than to stay open, so the state does not flutter. */
    private fun updateOpenState(points: List<Vec3>): Boolean {
        val straight = HandPoint.FINGERS.count { isStraight(points, it) }
        if (isOpen) {
            isOpen = straight >= FINGERS_TO_STAY_OPEN
        } else {
            openFrames = if (straight >= FINGERS_TO_OPEN) openFrames + 1 else 0
            isOpen = openFrames >= FRAMES_TO_OPEN
        }
        if (isOpen) openFrames = 0
        return isOpen
    }

    /** Compares bones with each other, so it works however the hand is turned. */
    private fun isStraight(points: List<Vec3>, base: Int): Boolean {
        val lower = (points[base + 1] - points[base]).normalizedOrNull() ?: return false
        val upper = (points[base + 3] - points[base + 1]).normalizedOrNull() ?: return false
        val palm = (points[base] - points[HandPoint.WRIST]).normalizedOrNull() ?: return false
        return (lower dot upper) > STRAIGHT_COSINE && (palm dot lower) > RAISED_COSINE
    }

    private fun measure(
        hand: HandObservation,
        points: List<Vec3>,
        imageAspect: Float,
        viewAspect: Float
    ): PalmPose? {
        val wrist = points[HandPoint.WRIST]
        val palm = points[HandPoint.MIDDLE_BASE] - wrist
        val up = palm.normalizedOrNull() ?: return null
        val side = (points[HandPoint.INDEX_BASE] - wrist) cross (points[HandPoint.LITTLE_BASE] - wrist)
        val normal = side.normalizedOrNull()?.let { if (it.z < 0) -it else it } ?: return null

        val center = PALM_POINTS.fold(Vec3(0f, 0f, 0f)) { sum, index -> sum + hand.points[index] } *
            (1f / PALM_POINTS.size)
        // The view crops the image at the sides or at the top and bottom.
        val visibleWidth = minOf(1f, viewAspect / imageAspect)
        val visibleHeight = minOf(1f, imageAspect / viewAspect)
        return PalmPose(
            centerX = (center.x - 0.5f) / visibleWidth + 0.5f,
            centerY = (center.y - 0.5f) / visibleHeight + 0.5f,
            // The length in 3D, so tilting the hand does not make the palm look shorter.
            size = palm.length / visibleHeight,
            up = up,
            normal = normal
        )
    }

    private fun smooth(raw: PalmPose, seconds: Float): PalmPose {
        val up = Vec3(
            direction[0].filter(raw.up.x, seconds),
            direction[1].filter(raw.up.y, seconds),
            direction[2].filter(raw.up.z, seconds)
        ).normalizedOrNull() ?: raw.up
        val normal = Vec3(
            direction[3].filter(raw.normal.x, seconds),
            direction[4].filter(raw.normal.y, seconds),
            direction[5].filter(raw.normal.z, seconds)
        )
        return PalmPose(
            centerX = centerX.filter(raw.centerX, seconds),
            centerY = centerY.filter(raw.centerY, seconds),
            size = size.filter(raw.size, seconds),
            up = up,
            // Smoothing the axes one by one skews them a little.
            normal = (normal - up * (normal dot up)).normalizedOrNull() ?: raw.normal
        )
    }

    private companion object {
        const val POSITION_CUTOFF = 2.5f
        const val POSITION_BETA = 12f
        const val SIZE_CUTOFF = 1.5f
        const val SIZE_BETA = 6f
        const val DIRECTION_CUTOFF = 1.5f
        const val DIRECTION_BETA = 1.5f

        const val HOLD_MILLIS = 200L
        const val MAX_STEP_MILLIS = 100L

        const val FINGERS_TO_OPEN = 4
        const val FINGERS_TO_STAY_OPEN = 3
        const val FRAMES_TO_OPEN = 2

        const val STRAIGHT_COSINE = 0.75f
        const val RAISED_COSINE = 0.5f

        val PALM_POINTS = listOf(HandPoint.WRIST) + HandPoint.FINGERS
    }
}
