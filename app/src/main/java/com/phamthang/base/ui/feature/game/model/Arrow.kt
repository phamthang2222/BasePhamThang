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
    var shakeOffset: Float = 0f,
    var hitFlashAlpha: Float = 0f,
    var blockedTargetDistance: Float = 0.35f
) {
    // Pre-parsed Color integer to prevent repeated string parsing inside onDraw()
    val colorInt: Int = parseHexColor(colorHex)

    fun totalPathLength(): Float {
        var total = 0f
        for (i in 0 until points.size - 1) {
            total += points[i].distanceTo(points[i + 1])
        }
        return total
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

    companion object {
        private fun parseHexColor(hex: String): Int {
            return try {
                val cleaned = hex.removePrefix("#")
                when (cleaned.length) {
                    6 -> (0xFF000000L or cleaned.toLong(16)).toInt()
                    8 -> cleaned.toLong(16).toInt()
                    else -> Color.parseColor(hex)
                }
            } catch (_: Throwable) {
                Color.CYAN
            }
        }
    }
}
