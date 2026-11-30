package com.phamthang.base.ui.feature.game.model

import kotlin.math.hypot

data class GamePoint(
    val x: Float,
    val y: Float
) {
    fun distanceTo(other: GamePoint): Float {
        return hypot(x - other.x, y - other.y)
    }

    operator fun plus(other: GamePoint): GamePoint = GamePoint(x + other.x, y + other.y)
    operator fun minus(other: GamePoint): GamePoint = GamePoint(x - other.x, y - other.y)
}
