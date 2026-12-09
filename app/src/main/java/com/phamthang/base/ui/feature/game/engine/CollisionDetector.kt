package com.phamthang.base.ui.feature.game.engine

import com.phamthang.base.ui.feature.game.model.Arrow
import com.phamthang.base.ui.feature.game.model.ArrowSegment
import com.phamthang.base.ui.feature.game.model.ArrowState
import com.phamthang.base.ui.feature.game.model.Direction
import com.phamthang.base.ui.feature.game.model.GamePoint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object CollisionDetector {

    private const val EPSILON = 0.25f

    data class CollisionResult(
        val isBlocked: Boolean,
        val blockingArrow: Arrow? = null,
        val distanceToObstacle: Float = Float.MAX_VALUE
    )

    /**
     * Checks if [targetArrow] can exit freely in its head direction.
     * [activeArrows] list of all arrows currently active in the level.
     * [boardWidth] and [boardHeight] bounds of the game zone.
     */
    fun checkExit(
        targetArrow: Arrow,
        activeArrows: List<Arrow>,
        boardWidth: Float,
        boardHeight: Float
    ): CollisionResult {
        val head = targetArrow.headPoint
        val dir = targetArrow.direction

        var closestDistance = Float.MAX_VALUE
        var obstacle: Arrow? = null

        // 1. Check self-blocking (e.g., U-shaped arrow whose head points back into its own body)
        val selfSegments = targetArrow.getSegments()
        if (selfSegments.size >= 2) {
            for (i in 0 until selfSegments.size - 1) {
                val dist = rayIntersectsSegment(head, dir, selfSegments[i])
                if (dist != null && dist > 0.05f && dist < closestDistance) {
                    closestDistance = dist
                    obstacle = targetArrow
                }
            }
        }

        // 2. Check collisions against active, stationary/shaking arrows
        val otherArrows = activeArrows.filter {
            it.id != targetArrow.id && it.state != ArrowState.EXITED && it.state != ArrowState.MOVING
        }

        for (arrow in otherArrows) {
            val segments = arrow.getSegments()
            for (segment in segments) {
                val dist = rayIntersectsSegment(head, dir, segment)
                if (dist != null && dist > 0.05f && dist < closestDistance) {
                    closestDistance = dist
                    obstacle = arrow
                }
            }
        }

        return if (obstacle != null) {
            CollisionResult(isBlocked = true, blockingArrow = obstacle, distanceToObstacle = closestDistance)
        } else {
            CollisionResult(isBlocked = false)
        }
    }

    /**
     * Tests ray intersection with a line segment.
     * Returns distance from ray origin if intersects, or null if no intersection.
     */
    private fun rayIntersectsSegment(
        origin: GamePoint,
        direction: Direction,
        segment: ArrowSegment
    ): Float? {
        val p1 = segment.start
        val p2 = segment.end

        when (direction) {
            Direction.RIGHT -> {
                // Ray: y = origin.y, x > origin.x
                if (segment.isVertical) {
                    val segX = p1.x
                    val minY = min(p1.y, p2.y) - EPSILON
                    val maxY = max(p1.y, p2.y) + EPSILON
                    if (segX > origin.x && origin.y in minY..maxY) {
                        return segX - origin.x
                    }
                } else if (segment.isHorizontal) {
                    if (abs(p1.y - origin.y) <= EPSILON) {
                        val minX = min(p1.x, p2.x)
                        val maxX = max(p1.x, p2.x)
                        if (maxX > origin.x) {
                            return max(0.1f, minX - origin.x)
                        }
                    }
                }
            }

            Direction.LEFT -> {
                // Ray: y = origin.y, x < origin.x
                if (segment.isVertical) {
                    val segX = p1.x
                    val minY = min(p1.y, p2.y) - EPSILON
                    val maxY = max(p1.y, p2.y) + EPSILON
                    if (segX < origin.x && origin.y in minY..maxY) {
                        return origin.x - segX
                    }
                } else if (segment.isHorizontal) {
                    if (abs(p1.y - origin.y) <= EPSILON) {
                        val minX = min(p1.x, p2.x)
                        val maxX = max(p1.x, p2.x)
                        if (minX < origin.x) {
                            return max(0.1f, origin.x - maxX)
                        }
                    }
                }
            }

            Direction.DOWN -> {
                // Ray: x = origin.x, y > origin.y
                if (segment.isHorizontal) {
                    val segY = p1.y
                    val minX = min(p1.x, p2.x) - EPSILON
                    val maxX = max(p1.x, p2.x) + EPSILON
                    if (segY > origin.y && origin.x in minX..maxX) {
                        return segY - origin.y
                    }
                } else if (segment.isVertical) {
                    if (abs(p1.x - origin.x) <= EPSILON) {
                        val minY = min(p1.y, p2.y)
                        val maxY = max(p1.y, p2.y)
                        if (maxY > origin.y) {
                            return max(0.1f, minY - origin.y)
                        }
                    }
                }
            }

            Direction.UP -> {
                // Ray: x = origin.x, y < origin.y
                if (segment.isHorizontal) {
                    val segY = p1.y
                    val minX = min(p1.x, p2.x) - EPSILON
                    val maxX = max(p1.x, p2.x) + EPSILON
                    if (segY < origin.y && origin.x in minX..maxX) {
                        return origin.y - segY
                    }
                } else if (segment.isVertical) {
                    if (abs(p1.x - origin.x) <= EPSILON) {
                        val minY = min(p1.y, p2.y)
                        val maxY = max(p1.y, p2.y)
                        if (minY < origin.y) {
                            return max(0.1f, origin.y - maxY)
                        }
                    }
                }
            }
        }
        return null
    }
}
