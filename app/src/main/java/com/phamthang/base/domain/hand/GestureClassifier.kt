package com.phamthang.base.domain.hand

/** Reads the gesture from which fingers are straight. Remembers the last hand, to avoid flutter. */
class GestureClassifier {

    private val isStraight = BooleanArray(HandPoint.FINGERS.size)
    private var gesture: HandGesture? = null
    private var candidate: HandGesture? = null
    private var candidateSince = 0L

    /**
     * Returns the gesture once it has been held for a moment, and until then the one before it.
     * Null means that the fingers match no gesture.
     *
     * @param points the hand points, with the same unit on all three axes
     */
    fun classify(points: List<Vec3>, timeMillis: Long): HandGesture? {
        HandPoint.FINGERS.forEachIndexed { finger, base ->
            isStraight[finger] = isStraight(points, base, wasStraight = isStraight[finger])
        }
        val seen = gestureOf(index = isStraight[0], middle = isStraight[1], isStraight[2], isStraight[3])
        if (seen != candidate) {
            candidate = seen
            candidateSince = timeMillis
        }
        val heldMillis = timeMillis - candidateSince
        if (heldMillis >= if (seen == null) MILLIS_TO_LEAVE else MILLIS_TO_CHANGE) gesture = seen
        return gesture
    }

    fun reset() {
        isStraight.fill(false)
        gesture = null
        candidate = null
    }

    private fun gestureOf(index: Boolean, middle: Boolean, ring: Boolean, little: Boolean) = when {
        index && middle && ring && little -> HandGesture.OPEN_PALM
        index && middle && !ring && !little -> HandGesture.TWO_FINGERS
        index && !middle && !ring && !little -> HandGesture.ONE_FINGER
        !index && !middle && !ring && !little -> HandGesture.FIST
        else -> null
    }

    /** Compares bones with each other, so it works however the hand is turned. */
    private fun isStraight(points: List<Vec3>, base: Int, wasStraight: Boolean): Boolean {
        val palm = (points[base] - points[HandPoint.WRIST]).normalizedOrNull() ?: return false
        val lower = (points[base + 1] - points[base]).normalizedOrNull() ?: return false
        val upper = (points[base + 3] - points[base + 1]).normalizedOrNull() ?: return false
        val slack = if (wasStraight) SLACK else 0f
        return (lower dot upper) > STRAIGHT_COSINE - slack && (palm dot lower) > RAISED_COSINE - slack
    }

    private companion object {
        const val STRAIGHT_COSINE = 0.75f
        const val RAISED_COSINE = 0.5f

        /** A straight finger has to bend this much further before it counts as bent. */
        const val SLACK = 0.2f

        const val MILLIS_TO_CHANGE = 80L
        const val MILLIS_TO_LEAVE = 200L
    }
}
