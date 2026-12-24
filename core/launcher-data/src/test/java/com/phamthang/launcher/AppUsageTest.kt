package com.phamthang.launcher

import com.phamthang.launcher.domain.model.app.AppUsage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUsageTest {

    private val usage = AppUsage(baselineTime = 1_000L, launchCounts = mapOf("opened/A" to 2))

    @Test
    fun installedAfterBaseline_andNeverOpened_isNew() {
        assertTrue(usage.isNew("new/A", firstInstallTime = 2_000L))
    }

    @Test
    fun installedBeforeLauncher_isNotNew() {
        assertFalse(usage.isNew("old/A", firstInstallTime = 500L))
    }

    @Test
    fun openedOnce_isNotNewAnymore() {
        assertFalse(usage.isNew("opened/A", firstInstallTime = 2_000L))
    }

    @Test
    fun defaultUsage_neverMarksAppsNew() {
        assertFalse(AppUsage().isNew("any/A", firstInstallTime = Long.MAX_VALUE - 1))
    }
}
