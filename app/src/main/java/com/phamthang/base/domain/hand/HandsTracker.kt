package com.phamthang.base.domain.hand

import javax.inject.Inject
import kotlin.math.hypot

/**
 * Follows both hands with one [HandTracker] each. Detections come in any order, so each one goes to
 * the tracker whose hand was last seen nearest to it.
 *
 * Not thread-safe: call it from one thread.
 */
class HandsTracker @Inject constructor() {

    private class Slot {
        val tracker = HandTracker()
        var place: Place? = null
    }

    /** Centre and length of a palm, in units of the image height. */
    private class Place(val x: Float, val y: Float, val size: Float) {
        fun distanceTo(other: Place) = hypot(x - other.x, y - other.y)
    }

    private class Match(val slot: Slot, val hand: Int, val distance: Float)

    private val slots = List(MAX_HANDS) { Slot() }

    /**
     * Returns [MAX_HANDS] poses. A hand keeps its place in the list for as long as it is followed, and
     * a place is null while its hand is away or makes no known gesture.
     *
     * The other parameters are those of [HandTracker.update].
     */
    fun update(
        hands: List<HandObservation>,
        imageAspect: Float,
        viewAspect: Float,
        timeMillis: Long
    ): List<HandPose?> {
        val places = hands.map { it.place(imageAspect) }
        val seen = places.indices.filter { index -> (0 until index).none { places[index].isSameHandAs(places[it]) } }
        val assigned = assign(seen, places, timeMillis)
        return slots.map { slot ->
            val index = assigned[slot]
            if (index != null) slot.place = places[index]
            slot.tracker.update(index?.let(hands::get), imageAspect, viewAspect, timeMillis)
        }
    }

    /** Returns the index of the hand for each slot that gets one. */
    private fun assign(seen: List<Int>, places: List<Place>, timeMillis: Long): Map<Slot, Int> {
        val assigned = mutableMapOf<Slot, Int>()
        val matches = slots.filter { it.tracker.isFollowing(timeMillis) }.flatMap { slot ->
            seen.mapNotNull { hand -> slot.place?.let { Match(slot, hand, it.distanceTo(places[hand])) } }
        }
        for (match in matches.sortedBy(Match::distance)) {
            if (match.distance > MAX_STEP || match.slot in assigned || match.hand in assigned.values) continue
            assigned[match.slot] = match.hand
        }
        for (hand in seen - assigned.values.toSet()) {
            // Another hand has come into view. An idle slot is better than one that waits for its hand.
            val slot = slots.filter { it !in assigned }.minByOrNull { it.tracker.isFollowing(timeMillis) } ?: break
            slot.tracker.reset()
            assigned[slot] = hand
        }
        return assigned
    }

    /** The detector sometimes finds one hand twice. */
    private fun Place.isSameHandAs(other: Place) = distanceTo(other) < SAME_HAND * maxOf(size, other.size)

    private fun HandObservation.place(imageAspect: Float): Place {
        val wrist = points[HandPoint.WRIST]
        val knuckle = points[HandPoint.MIDDLE_BASE]
        return Place(
            x = (wrist.x + knuckle.x) / 2 * imageAspect,
            y = (wrist.y + knuckle.y) / 2,
            size = hypot((wrist.x - knuckle.x) * imageAspect, wrist.y - knuckle.y)
        )
    }

    companion object {
        const val MAX_HANDS = 2

        /** Further than a hand moves between two camera frames, in image heights. */
        private const val MAX_STEP = 0.35f

        /** In palm lengths. */
        private const val SAME_HAND = 0.35f
    }
}
