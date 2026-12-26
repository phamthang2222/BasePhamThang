package com.phamthang.base.domain.hand

import kotlin.math.PI
import kotlin.math.abs

/**
 * Smooths a noisy signal: strongly while it is nearly still, so it does not shake, and barely while
 * it moves fast, so it does not lag. See https://gery.casiez.net/1euro/.
 */
class OneEuroFilter(private val minCutoff: Float, private val beta: Float) {

    private var value: Float? = null
    private var speed = 0f

    fun filter(input: Float, seconds: Float): Float {
        val previous = value
        if (previous == null || seconds <= 0f) {
            value = previous ?: input
            return value ?: input
        }
        val rawSpeed = (input - previous) / seconds
        speed += (rawSpeed - speed) * smoothing(SPEED_CUTOFF, seconds)
        val result = previous + (input - previous) * smoothing(minCutoff + beta * abs(speed), seconds)
        value = result
        return result
    }

    fun reset() {
        value = null
        speed = 0f
    }

    private fun smoothing(cutoff: Float, seconds: Float): Float {
        val step = 2 * PI.toFloat() * cutoff * seconds
        return step / (step + 1)
    }

    private companion object {
        const val SPEED_CUTOFF = 1f
    }
}
