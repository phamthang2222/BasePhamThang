package com.phamthang.base.domain.hand

/**
 * Turns raw hand detections into a steady [HandPose], or null while there is no known gesture.
 *
 * Not thread-safe: call it from one thread.
 */
class HandTracker {

    private val classifier = GestureClassifier()
    private val center = PointFilter(POSITION_CUTOFF, POSITION_BETA)
    private val indexTip = PointFilter(POSITION_CUTOFF, POSITION_BETA)
    private val middleTip = PointFilter(POSITION_CUTOFF, POSITION_BETA)
    private val indexBase = PointFilter(POSITION_CUTOFF, POSITION_BETA)
    private val size = OneEuroFilter(SIZE_CUTOFF, SIZE_BETA)
    private val direction = List(6) { OneEuroFilter(DIRECTION_CUTOFF, DIRECTION_BETA) }

    private var pose: HandPose? = null
    private var lastSeenMillis: Long? = null
    private var lastUpdateMillis = 0L

    /**
     * @param hand the hand in this camera frame, if one was found
     * @param imageAspect width divided by height of the upright camera image
     * @param viewAspect width divided by height of the view, which shows the centre of the image
     */
    fun update(hand: HandObservation?, imageAspect: Float, viewAspect: Float, timeMillis: Long): HandPose? {
        if (hand == null) {
            // Detection drops out for a frame or two now and then. Do not flicker with it.
            if (!isFollowing(timeMillis)) reset()
            return pose
        }
        lastSeenMillis = timeMillis
        // Right, up and towards the viewer, all in units of the image height.
        val points = hand.points.map { Vec3(it.x * imageAspect, -it.y, -it.z * imageAspect) }
        val gesture = classifier.classify(points, timeMillis)
        if (gesture == null) {
            clearPose()
            return null
        }
        val raw = measure(gesture, hand, points, imageAspect, viewAspect) ?: return pose
        val seconds = (timeMillis - lastUpdateMillis).coerceIn(0L, MAX_STEP_MILLIS) / 1000f
        lastUpdateMillis = timeMillis
        return smooth(raw, seconds).also { pose = it }
    }

    /** True until the hand has been gone for longer than a short dropout. */
    fun isFollowing(timeMillis: Long): Boolean =
        lastSeenMillis?.let { timeMillis - it <= HOLD_MILLIS } ?: false

    fun reset() {
        lastSeenMillis = null
        classifier.reset()
        clearPose()
    }

    private fun clearPose() {
        pose = null
        center.reset()
        indexTip.reset()
        middleTip.reset()
        indexBase.reset()
        size.reset()
        direction.forEach(OneEuroFilter::reset)
    }

    private fun measure(
        gesture: HandGesture,
        hand: HandObservation,
        points: List<Vec3>,
        imageAspect: Float,
        viewAspect: Float
    ): HandPose? {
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
        fun toView(point: Vec3) = ViewPoint(
            x = (point.x - 0.5f) / visibleWidth + 0.5f,
            y = (point.y - 0.5f) / visibleHeight + 0.5f
        )
        return HandPose(
            gesture = gesture,
            center = toView(center),
            indexTip = toView(hand.points[HandPoint.INDEX_TIP]),
            middleTip = toView(hand.points[HandPoint.MIDDLE_TIP]),
            indexBase = toView(hand.points[HandPoint.INDEX_BASE]),
            // The length in 3D, so tilting the hand does not make the palm look shorter.
            size = palm.length / visibleHeight,
            up = up,
            normal = normal
        )
    }

    private fun smooth(raw: HandPose, seconds: Float): HandPose {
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
        return HandPose(
            gesture = raw.gesture,
            center = center.filter(raw.center, seconds),
            indexTip = indexTip.filter(raw.indexTip, seconds),
            middleTip = middleTip.filter(raw.middleTip, seconds),
            indexBase = indexBase.filter(raw.indexBase, seconds),
            size = size.filter(raw.size, seconds),
            up = up,
            // Smoothing the axes one by one skews them a little.
            normal = (normal - up * (normal dot up)).normalizedOrNull() ?: raw.normal
        )
    }

    private class PointFilter(minCutoff: Float, beta: Float) {
        private val x = OneEuroFilter(minCutoff, beta)
        private val y = OneEuroFilter(minCutoff, beta)

        fun filter(point: ViewPoint, seconds: Float) =
            ViewPoint(x.filter(point.x, seconds), y.filter(point.y, seconds))

        fun reset() {
            x.reset()
            y.reset()
        }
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

        val PALM_POINTS = listOf(HandPoint.WRIST) + HandPoint.FINGERS
    }
}
