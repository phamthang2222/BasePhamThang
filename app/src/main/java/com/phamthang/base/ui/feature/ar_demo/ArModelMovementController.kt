package com.phamthang.base.ui.feature.ar_demo

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Pure Kotlin 3D movement, rotation interpolation, jump physics, terrain-height smoothing,
 * and animation state machine for an AR 3D model (Right-Handed Y-Up: ARCore / Filament).
 */
class ArModelMovementController(
    private val walkSpeedMetersPerSec: Float = 0.65f,
    private val runSpeedMetersPerSec: Float = 1.25f,
    private val runThreshold: Float = 0.72f,
    private val deadZone: Float = 0.08f,
    private val rotationSmoothness: Float = 12f,
    private val groundFollowSmoothness: Float = 10f,
    private val jumpVelocity: Float = 2.2f,
    private val gravity: Float = -9.8f
) {

    enum class AnimationState {
        IDLE, WALK, RUN, JUMP
    }

    data class JoystickInput(
        val x: Float = 0f,
        val y: Float = 0f,
        val strength: Float = 0f
    )

    data class ModelTransform(
        val x: Float = 0f,
        val y: Float = 0f,
        val z: Float = 0f,
        val yawDegrees: Float = 0f,
        val animationState: AnimationState = AnimationState.IDLE
    )

    private var posX: Float = 0f
    private var groundY: Float = 0f
    private var jumpOffsetY: Float = 0f
    private var posZ: Float = 0f
    private var yawDegrees: Float = 0f
    private var verticalVelocity: Float = 0f
    private var isGrounded: Boolean = true

    fun reset(x: Float = 0f, y: Float = 0f, z: Float = 0f, yawDeg: Float = 0f): ModelTransform {
        posX = x
        groundY = y
        jumpOffsetY = 0f
        posZ = z
        yawDegrees = normalizeAngleDegrees(yawDeg)
        verticalVelocity = 0f
        isGrounded = true
        return currentTransform(AnimationState.IDLE)
    }

    fun triggerJump(): Boolean {
        if (!isGrounded) return false
        isGrounded = false
        verticalVelocity = jumpVelocity
        return true
    }

    /**
     * Advances the model transform by [deltaTimeSeconds] (clamped to avoid huge frame spikes).
     *
     * @param input Normalized joystick vector `(x, y)` and `strength` in `[0, 1]`.
     * @param cameraForwardX Camera forward X component in world space (ARCore `-Z` camera axis).
     * @param cameraForwardZ Camera forward Z component in world space (ARCore `-Z` camera axis).
     * @param targetGroundY Optional terrain elevation `Y` from downward raycast/hit-test.
     */
    fun step(
        deltaTimeSeconds: Float,
        input: JoystickInput,
        cameraForwardX: Float,
        cameraForwardZ: Float,
        targetGroundY: Float? = null
    ): ModelTransform {
        val dt = deltaTimeSeconds.coerceIn(0f, 0.1f)
        if (dt <= 0f) {
            return currentTransform(resolveAnimationState(input.strength))
        }

        // 1. Horizontal camera-relative movement on XZ plane
        val isMoving = input.strength >= deadZone && hypot(input.x, input.y) > 1e-4f
        if (isMoving) {
            val forwardLen = hypot(cameraForwardX, cameraForwardZ)
            val fwdX = if (forwardLen > 1e-5f) cameraForwardX / forwardLen else 0f
            val fwdZ = if (forwardLen > 1e-5f) cameraForwardZ / forwardLen else -1f

            // In Right-Handed Y-Up: right = forward x up(0, 1, 0) = (-fwdZ, 0, fwdX)
            val rightX = -fwdZ
            val rightZ = fwdX

            val rawDirX = fwdX * input.y + rightX * input.x
            val rawDirZ = fwdZ * input.y + rightZ * input.x
            val rawLen = hypot(rawDirX, rawDirZ)

            if (rawLen > 1e-5f) {
                val dirX = rawDirX / rawLen
                val dirZ = rawDirZ / rawLen

                val maxSpeed = if (input.strength >= runThreshold) {
                    runSpeedMetersPerSec
                } else {
                    walkSpeedMetersPerSec
                }
                val speed = maxSpeed * input.strength.coerceIn(0f, 1f)

                posX += dirX * speed * dt
                posZ += dirZ * speed * dt

                // 2. Smooth yaw rotation to face movement direction (+Z is 0 deg in glTF)
                val targetYaw = (atan2(dirX.toDouble(), dirZ.toDouble()) * 180.0 / PI).toFloat()
                val shortestDelta = shortestAngleDeltaDegrees(yawDegrees, targetYaw)
                val blend = 1f - exp(-rotationSmoothness * dt)
                yawDegrees = normalizeAngleDegrees(yawDegrees + shortestDelta * blend)
            }
        }

        // 3. Smooth terrain height following (climbing tables/stairs)
        if (targetGroundY != null) {
            val groundBlend = 1f - exp(-groundFollowSmoothness * dt)
            groundY += (targetGroundY - groundY) * groundBlend
        }

        // 4. Jump vertical physics
        if (!isGrounded) {
            verticalVelocity += gravity * dt
            jumpOffsetY += verticalVelocity * dt
            if (jumpOffsetY <= 0f) {
                jumpOffsetY = 0f
                verticalVelocity = 0f
                isGrounded = true
            }
        }

        return currentTransform(resolveAnimationState(input.strength))
    }

    private fun resolveAnimationState(strength: Float): AnimationState {
        return when {
            !isGrounded -> AnimationState.JUMP
            strength < deadZone -> AnimationState.IDLE
            strength >= runThreshold -> AnimationState.RUN
            else -> AnimationState.WALK
        }
    }

    private fun currentTransform(state: AnimationState): ModelTransform {
        return ModelTransform(
            x = posX,
            y = groundY + jumpOffsetY,
            z = posZ,
            yawDegrees = yawDegrees,
            animationState = state
        )
    }

    companion object {
        fun normalizeAngleDegrees(angle: Float): Float {
            var a = angle % 360f
            if (a > 180f) a -= 360f
            if (a < -180f) a += 360f
            return a
        }

        fun shortestAngleDeltaDegrees(currentDeg: Float, targetDeg: Float): Float {
            return normalizeAngleDegrees(targetDeg - currentDeg)
        }
    }
}
