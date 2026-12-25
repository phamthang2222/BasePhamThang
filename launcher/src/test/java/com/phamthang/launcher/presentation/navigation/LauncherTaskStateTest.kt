package com.phamthang.launcher.presentation.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherTaskStateTest {

    @Test
    fun initialState_isNotAliveAndHasNoTaskId() {
        val state = LauncherTaskState()
        assertFalse(state.isLauncherAlive)
        assertNull(state.activeTaskId)
    }

    @Test
    fun onLauncherCreated_marksAliveWithTaskId() {
        val state = LauncherTaskState()
        state.onLauncherCreated(instanceToken = 1, taskId = 42)
        assertTrue(state.isLauncherAlive)
        assertEquals(42, state.activeTaskId)
    }

    @Test
    fun recreateOverlap_keepsAliveAndReturnsLatestTaskId() {
        val state = LauncherTaskState()
        state.onLauncherCreated(instanceToken = 1, taskId = 10)
        state.onLauncherCreated(instanceToken = 2, taskId = 20)
        assertTrue(state.isLauncherAlive)
        assertEquals(20, state.activeTaskId)

        state.onLauncherDestroyed(instanceToken = 1)
        assertTrue(state.isLauncherAlive)
        assertEquals(20, state.activeTaskId)
    }

    @Test
    fun onLauncherDestroyed_lastInstanceResetsState() {
        val state = LauncherTaskState()
        state.onLauncherCreated(instanceToken = 1, taskId = 42)
        state.onLauncherDestroyed(instanceToken = 1)
        assertFalse(state.isLauncherAlive)
        assertNull(state.activeTaskId)
    }

    @Test
    fun onLauncherDestroyed_unknownTokenIsNoOp() {
        val state = LauncherTaskState()
        state.onLauncherCreated(instanceToken = 1, taskId = 42)
        state.onLauncherDestroyed(instanceToken = 99)
        assertTrue(state.isLauncherAlive)
        assertEquals(42, state.activeTaskId)
    }
}
