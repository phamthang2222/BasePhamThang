package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.Vec3

/** Where one bone of a bendable shape goes. [forward] and [back] are unit vectors at a right angle. */
class Joint(val position: Vec3, val forward: Vec3, val back: Vec3, val scale: Float = 1f)

/** A path through [points], measured from the first one. */
class Curve(private val points: List<Vec3>) {

    private val distances = FloatArray(points.size)

    init {
        for (index in 1 until points.size) {
            distances[index] = distances[index - 1] + (points[index] - points[index - 1]).length
        }
    }

    val length: Float get() = distances.last()

    /** Goes straight on beyond the first point and stops at the last one. */
    fun at(distance: Float): Vec3 {
        if (points.size < 2 || distance >= length) return points.last()
        val end = distances.indexOfFirst { it > distance }.coerceAtLeast(1)
        val gap = distances[end] - distances[end - 1]
        return points[end - 1] + (points[end] - points[end - 1]) * ((distance - distances[end - 1]) / gap)
    }

    /**
     * Lays a body along this path, with its head at the first point.
     *
     * @param size size of the body. It gets thin where it is longer than the path.
     * @param backAt the side to which the back of the body turns at a point
     */
    fun spine(size: Float, backAt: (Vec3) -> Vec3): (Float) -> Joint = { behindHead ->
        val position = at(behindHead)
        val reach = size * 0.05f
        val forward = (at(behindHead - reach) - at(behindHead + reach)).normalizedOrNull() ?: UP
        val aside = backAt(position)
        val back = (aside - forward * (aside dot forward)).normalizedOrNull()
            ?: (forward cross TOWARDS_VIEWER).normalizedOrNull() ?: TOWARDS_VIEWER
        Joint(position, forward, back, ((length - behindHead) / (size * 0.3f)).coerceIn(0f, 1f))
    }

    companion object {
        private val UP = Vec3(0f, 1f, 0f)
        private val TOWARDS_VIEWER = Vec3(0f, 0f, 1f)

        /** Rounds the corners between [corners] with a Catmull-Rom curve. */
        fun smooth(corners: List<Vec3>, steps: Int): List<Vec3> = buildList {
            for (index in 0 until corners.lastIndex) {
                val a = corners[maxOf(index - 1, 0)]
                val b = corners[index]
                val c = corners[index + 1]
                val d = corners[minOf(index + 2, corners.lastIndex)]
                for (step in 0 until steps) {
                    val t = step / steps.toFloat()
                    add(
                        (b * 2f + (c - a) * t + (a * 2f - b * 5f + c * 4f - d) * (t * t) +
                            (b * 3f - a - c * 3f + d) * (t * t * t)) * 0.5f
                    )
                }
            }
            add(corners.last())
        }
    }
}
