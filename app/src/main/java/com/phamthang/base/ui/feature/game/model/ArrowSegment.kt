package com.phamthang.base.ui.feature.game.model

import kotlin.math.max
import kotlin.math.min

data class ArrowSegment(
    val start: GamePoint,
    val end: GamePoint,
    val arrowId: String
) {
    val isHorizontal: Boolean get() = start.y == end.y
    val isVertical: Boolean get() = start.x == end.x

    val minX: Float get() = min(start.x, end.x)
    val maxX: Float get() = max(start.x, end.x)
    val minY: Float get() = min(start.y, end.y)
    val maxY: Float get() = max(start.y, end.y)

    fun containsPoint(p: GamePoint, tolerance: Float = 0.35f): Boolean {
        if (isHorizontal) {
            val inY = (p.y >= minY - tolerance) && (p.y <= maxY + tolerance)
            val inX = (p.x >= minX - tolerance) && (p.x <= maxX + tolerance)
            return inX && inY
        } else if (isVertical) {
            val inX = (p.x >= minX - tolerance) && (p.x <= maxX + tolerance)
            val inY = (p.y >= minY - tolerance) && (p.y <= maxY + tolerance)
            return inX && inY
        } else {
            // General segment distance check
            val length = start.distanceTo(end)
            if (length == 0f) return start.distanceTo(p) <= tolerance
            val t = max(0f, min(1f, ((p.x - start.x) * (end.x - start.x) + (p.y - start.y) * (end.y - start.y)) / (length * length)))
            val projX = start.x + t * (end.x - start.x)
            val projY = start.y + t * (end.y - start.y)
            return p.distanceTo(GamePoint(projX, projY)) <= tolerance
        }
    }
}
