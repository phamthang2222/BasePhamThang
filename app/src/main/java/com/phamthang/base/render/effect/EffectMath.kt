package com.phamthang.base.render.effect

import kotlin.math.PI

internal const val TWO_PI = 2 * PI.toFloat()

/** Moves [value] towards [target] by at most [step]. */
internal fun approach(value: Float, target: Float, step: Float): Float =
    if (value < target) minOf(value + step, target) else maxOf(value - step, target)

/** Eases a value between 0 and 1, so it starts and stops gently. */
internal fun ease(value: Float): Float = value * value * (3 - 2 * value)
