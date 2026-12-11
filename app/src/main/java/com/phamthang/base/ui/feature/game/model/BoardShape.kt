package com.phamthang.base.ui.feature.game.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

enum class BoardShape(val displayName: String, val fillRatio: Float) {
    RECTANGLE("Classic", 1.00f),
    CROSS("Cross", 0.66f),
    TRIANGLE("Triangle", 0.50f),
    PENTAGON("Pentagon", 0.65f),
    HEXAGON("Hexagon", 0.71f),
    STAR("Star", 0.42f),
    DIAMOND("Diamond", 0.55f),
    HEART("Heart", 0.70f);

    /**
     * Checks whether normalized coordinates (u, v) in [-1..1] lie inside the board shape.
     * u: horizontal normalized axis (-1 left .. +1 right)
     * v: vertical normalized axis (-1 top .. +1 bottom)
     */
    fun containsNormalized(u: Float, v: Float): Boolean {
        return when (this) {
            RECTANGLE -> abs(u) <= 1.0f && abs(v) <= 1.0f

            CROSS -> (abs(u) <= 0.42f && abs(v) <= 1.0f) ||
                (abs(v) <= 0.42f && abs(u) <= 1.0f)

            TRIANGLE -> {
                if (v < -1.0f || v > 0.92f) return false
                val halfWidthAtV = ((v + 1.0f) / 1.92f) * 1.05f
                abs(u) <= halfWidthAtV
            }

            PENTAGON -> isInsideRegularPolygon(u, v, sides = 5, radius = 1.05)

            HEXAGON -> isInsideRegularPolygon(u, v, sides = 6, radius = 1.05)

            STAR -> isInsideFivePointStar(u, v, outerR = 1.08, innerR = 0.54)

            DIAMOND -> abs(u) + abs(v) <= 1.05f

            HEART -> {
                val x = u * 1.15f
                val y = -(v - 0.05f) * 1.15f
                val t = x * x + y * y - 1.0f
                (t * t * t) - (x * x * y * y * y) <= 0.0f
            }
        }
    }

    companion object {
        val SPECIAL_SHAPES = listOf(
            CROSS,
            TRIANGLE,
            PENTAGON,
            HEXAGON,
            STAR,
            DIAMOND,
            HEART
        )

        fun forLevel(levelNumber: Int, difficulty: LevelDifficulty): BoardShape {
            if (difficulty == LevelDifficulty.EASY) return RECTANGLE
            if (difficulty == LevelDifficulty.IMPOSSIBLE) {
                return when (levelNumber) {
                    98 -> CROSS
                    99 -> HEART
                    100 -> STAR
                    else -> STAR
                }
            }
            val index = ((levelNumber - 1) % SPECIAL_SHAPES.size + SPECIAL_SHAPES.size) % SPECIAL_SHAPES.size
            return SPECIAL_SHAPES[index]
        }

        private fun isInsideRegularPolygon(
            u: Float,
            v: Float,
            sides: Int,
            radius: Double
        ): Boolean {
            val step = (2.0 * PI) / sides
            val halfStep = PI / sides
            val maxProjection = radius * cos(halfStep)
            for (i in 0 until sides) {
                val normalAngle = -PI / 2.0 + halfStep + i * step
                val proj = u * cos(normalAngle) + v * sin(normalAngle)
                if (proj > maxProjection) return false
            }
            return true
        }

        private fun isInsideFivePointStar(
            u: Float,
            v: Float,
            outerR: Double,
            innerR: Double
        ): Boolean {
            val r = hypot(u.toDouble(), v.toDouble())
            if (r <= innerR) return true
            if (r > outerR) return false

            val sector = (2.0 * PI) / 5.0
            val halfSector = PI / 5.0
            val theta = atan2(v.toDouble(), u.toDouble())
            val rel = ((theta + PI / 2.0) % sector + sector) % sector
            val phi = min(rel, sector - rel)

            val denom = outerR * sin(phi) + innerR * sin(halfSector - phi)
            if (denom <= 1e-6) return false
            val rMax = (outerR * innerR * sin(halfSector)) / denom
            return r <= rMax
        }
    }
}
