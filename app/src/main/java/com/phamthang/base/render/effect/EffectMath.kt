package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal const val TWO_PI = 2 * PI.toFloat()

/** Moves [value] towards [target] by at most [step]. */
internal fun approach(value: Float, target: Float, step: Float): Float =
    if (value < target) minOf(value + step, target) else maxOf(value - step, target)

/** Eases a value between 0 and 1, so it starts and stops gently. */
internal fun ease(value: Float): Float = value * value * (3 - 2 * value)

/** A vector on the screen. The angle is in radians, starting from the right. */
internal fun direction(angle: Float, length: Float) = Vec3(cos(angle) * length, sin(angle) * length, 0f)

internal fun Random.angle() = nextFloat() * TWO_PI
