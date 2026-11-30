package com.phamthang.base.ui.feature.game.model

import android.graphics.Color

enum class ArrowState {
    IDLE,
    MOVING,
    EXITED,
    BLOCKED_SHAKING
}

data class Arrow(
    val id: String,
    val points: List<GamePoint>,
    val colorHex: String = "#29B6F6",
    var state: ArrowState = ArrowState.IDLE,
    var isGlowing: Boolean = false,
    var exitProgress: Float = 0f,
    var shakeOffset: Float = 0f
) {
    // Pre-parsed Color integer to prevent repeated string parsing inside onDraw()
    val colorInt: Int = try {
        Color.parseColor(colorHex)
    } catch (_: Exception) {
        Color.CYAN
    }

    val headPoint: GamePoint get() = points.last()
    val tailPoint: GamePoint get() = points.first()

    val direction: Direction
        get() {
            if (points.size >= 2) {
                val pLast = points.last()
                val pPrev = points[points.size - 2]
                return Direction.fromDelta(pLast.x - pPrev.x, pLast.y - pPrev.y)
            }
            return Direction.RIGHT
        }

    fun getSegments(): List<ArrowSegment> {
        val segments = mutableListOf<ArrowSegment>()
        for (i in 0 until points.size - 1) {
            segments.add(ArrowSegment(points[i], points[i + 1], id))
        }
        return segments
    }

    fun contains(point: GamePoint, tolerance: Float = 0.4f): Boolean {
        return getSegments().any { it.containsPoint(point, tolerance) }
    }
}
