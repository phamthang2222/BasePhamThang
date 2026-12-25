package com.phamthang.launcher.presentation.navigation

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks whether [com.phamthang.launcher.ui.LauncherActivity] is currently alive in this process
 * and its task ID, without retaining any Activity reference.
 */
@Singleton
class LauncherTaskState @Inject constructor() {

    private val activeInstances = linkedMapOf<Int, Int>()

    val isLauncherAlive: Boolean
        get() = synchronized(activeInstances) { activeInstances.isNotEmpty() }

    val activeTaskId: Int?
        get() = synchronized(activeInstances) { activeInstances.values.lastOrNull() }

    fun onLauncherCreated(instanceToken: Int, taskId: Int) {
        synchronized(activeInstances) {
            activeInstances[instanceToken] = taskId
        }
    }

    fun onLauncherDestroyed(instanceToken: Int) {
        synchronized(activeInstances) {
            activeInstances.remove(instanceToken)
        }
    }
}
