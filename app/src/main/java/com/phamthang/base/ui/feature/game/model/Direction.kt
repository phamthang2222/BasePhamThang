package com.phamthang.base.ui.feature.game.model

enum class Direction(val dx: Float, val dy: Float, val angleDeg: Float) {
    RIGHT(1f, 0f, 0f),
    DOWN(0f, 1f, 90f),
    LEFT(-1f, 0f, 180f),
    UP(0f, -1f, 270f);

    companion object {
        fun fromDelta(dx: Float, dy: Float): Direction {
            return when {
                dx > 0 -> RIGHT
                dx < 0 -> LEFT
                dy > 0 -> DOWN
                else -> UP
            }
        }
    }
}
