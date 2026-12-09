package com.phamthang.base.ui.feature.ar_demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArModelMovementControllerTest {

    @Test
    fun `pushing joystick up moves model along camera forward direction`() {
        val controller = ArModelMovementController(walkSpeedMetersPerSec = 1.0f, runSpeedMetersPerSec = 1.0f)
        controller.reset()

        // Camera facing -Z: pushing joystick UP (y = +1) should decrease Z
        val transform = controller.step(
            deltaTimeSeconds = 0.1f,
            input = ArModelMovementController.JoystickInput(x = 0f, y = 1f, strength = 0.5f),
            cameraForwardX = 0f,
            cameraForwardZ = -1f
        )

        assertEquals(0f, transform.x, 1e-4f)
        assertTrue("Expected Z < 0 when moving forward along -Z, got ${transform.z}", transform.z < -0.04f)
        assertEquals(ArModelMovementController.AnimationState.WALK, transform.animationState)
    }

    @Test
    fun `pushing joystick right with rotated camera moves along camera right vector`() {
        val controller = ArModelMovementController(walkSpeedMetersPerSec = 1.0f, runSpeedMetersPerSec = 1.0f)
        controller.reset()

        // Camera facing +X: camera right in right-handed Y-up is +Z
        val transform = controller.step(
            deltaTimeSeconds = 0.1f,
            input = ArModelMovementController.JoystickInput(x = 1f, y = 0f, strength = 1.0f),
            cameraForwardX = 1f,
            cameraForwardZ = 0f
        )

        assertEquals(0f, transform.x, 1e-4f)
        assertTrue("Expected Z > 0 when moving right while camera faces +X, got ${transform.z}", transform.z > 0.09f)
        assertEquals(ArModelMovementController.AnimationState.RUN, transform.animationState)
    }

    @Test
    fun `yaw smoothly rotates toward movement direction using shortest arc`() {
        val controller = ArModelMovementController()
        controller.reset(yawDeg = 170f)

        // Move toward -X (target yaw = -90 deg). Shortest delta from +170 to -90 is +100 deg (crossing +180/-180)
        var last = controller.reset(yawDeg = 170f)
        repeat(40) {
            last = controller.step(
                deltaTimeSeconds = 0.016f,
                input = ArModelMovementController.JoystickInput(x = -1f, y = 0f, strength = 0.5f),
                cameraForwardX = 0f,
                cameraForwardZ = -1f
            )
        }

        assertEquals(-90f, last.yawDegrees, 2.0f)
    }

    @Test
    fun `jump elevates model then lands back on ground`() {
        val controller = ArModelMovementController()
        controller.reset()

        assertTrue(controller.triggerJump())
        val midAir = controller.step(
            deltaTimeSeconds = 0.05f,
            input = ArModelMovementController.JoystickInput(),
            cameraForwardX = 0f,
            cameraForwardZ = -1f
        )
        assertTrue("Expected positive Y during jump, got ${midAir.y}", midAir.y > 0f)
        assertEquals(ArModelMovementController.AnimationState.JUMP, midAir.animationState)

        var landed = midAir
        repeat(30) {
            landed = controller.step(
                deltaTimeSeconds = 0.05f,
                input = ArModelMovementController.JoystickInput(),
                cameraForwardX = 0f,
                cameraForwardZ = -1f
            )
        }
        assertEquals(0f, landed.y, 1e-4f)
        assertEquals(ArModelMovementController.AnimationState.IDLE, landed.animationState)
    }

    @Test
    fun `terrain height following smoothly interpolates Y toward target plane`() {
        val controller = ArModelMovementController()
        controller.reset(y = 0f)

        var current = controller.reset(y = 0f)
        repeat(50) {
            current = controller.step(
                deltaTimeSeconds = 0.02f,
                input = ArModelMovementController.JoystickInput(),
                cameraForwardX = 0f,
                cameraForwardZ = -1f,
                targetGroundY = 0.75f
            )
        }

        assertEquals(0.75f, current.y, 0.01f)
    }
}
