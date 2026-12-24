package com.phamthang.launcher

import com.phamthang.launcher.domain.model.badge.ActiveNotificationInfo
import com.phamthang.launcher.domain.model.badge.AppBadgeConfig
import com.phamthang.launcher.domain.model.badge.BadgeCounter
import com.phamthang.launcher.domain.model.badge.NotificationBucket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgeCounterTest {

    @Test
    fun defaultConfig_enabledWithAllFourBuckets() {
        val config = AppBadgeConfig()
        assertTrue(config.enabled)
        assertEquals(
            setOf(
                NotificationBucket.REAL_TIME,
                NotificationBucket.CONVERSATIONS,
                NotificationBucket.NOTIFICATIONS,
                NotificationBucket.SILENT,
            ),
            config.buckets,
        )
        assertTrue(BadgeCounter.isDefaultConfig(config))
        assertFalse(BadgeCounter.isDefaultConfig(config.copy(enabled = false)))
        assertFalse(BadgeCounter.isDefaultConfig(config.copy(buckets = setOf(NotificationBucket.CONVERSATIONS))))
    }

    @Test
    fun computeCounts_allowsAllBucketsByDefault() {
        val notifications = listOf(
            ActiveNotificationInfo("k1", "com.chat", NotificationBucket.REAL_TIME),
            ActiveNotificationInfo("k2", "com.chat", NotificationBucket.CONVERSATIONS),
            ActiveNotificationInfo("k3", "com.chat", NotificationBucket.NOTIFICATIONS),
            ActiveNotificationInfo("k4", "com.chat", NotificationBucket.SILENT),
            ActiveNotificationInfo("k5", "com.mail", NotificationBucket.NOTIFICATIONS),
        )

        val counts = BadgeCounter.computeCounts(notifications, emptyMap())
        assertEquals(mapOf("com.chat" to 4, "com.mail" to 1), counts)
    }

    @Test
    fun computeCounts_disabledAppReturnsNoEntry() {
        val notifications = listOf(
            ActiveNotificationInfo("k1", "com.chat", NotificationBucket.CONVERSATIONS),
            ActiveNotificationInfo("k2", "com.mail", NotificationBucket.NOTIFICATIONS),
        )
        val configs = mapOf(
            "com.chat" to AppBadgeConfig(enabled = false),
        )

        val counts = BadgeCounter.computeCounts(notifications, configs)
        assertEquals(mapOf("com.mail" to 1), counts)
        assertFalse("com.chat" in counts)
    }

    @Test
    fun computeCounts_filtersByEnabledBucketsAndOmitsZero() {
        val notifications = listOf(
            ActiveNotificationInfo("k1", "com.chat", NotificationBucket.CONVERSATIONS),
            ActiveNotificationInfo("k2", "com.chat", NotificationBucket.SILENT),
            ActiveNotificationInfo("k3", "com.chat", NotificationBucket.NOTIFICATIONS),
            ActiveNotificationInfo("k4", "com.news", NotificationBucket.SILENT),
        )
        val configs = mapOf(
            "com.chat" to AppBadgeConfig(
                enabled = true,
                buckets = setOf(NotificationBucket.CONVERSATIONS, NotificationBucket.NOTIFICATIONS),
            ),
            "com.news" to AppBadgeConfig(
                enabled = true,
                buckets = setOf(NotificationBucket.CONVERSATIONS),
            ),
        )

        val counts = BadgeCounter.computeCounts(notifications, configs)
        assertEquals(mapOf("com.chat" to 2), counts)
        assertFalse("com.news" in counts)
    }

    @Test
    fun computeCounts_deduplicatesByNotificationKey() {
        val notifications = listOf(
            ActiveNotificationInfo("dup-key", "com.chat", NotificationBucket.CONVERSATIONS),
            ActiveNotificationInfo("dup-key", "com.chat", NotificationBucket.CONVERSATIONS),
            ActiveNotificationInfo("dup-key", "com.chat", NotificationBucket.SILENT),
            ActiveNotificationInfo("unique-key", "com.chat", NotificationBucket.NOTIFICATIONS),
        )

        val counts = BadgeCounter.computeCounts(notifications, emptyMap())
        assertEquals(mapOf("com.chat" to 2), counts)
    }

    @Test
    fun formatBadgeText_capsAt99Plus() {
        assertEquals("1", BadgeCounter.formatBadgeText(1))
        assertEquals("9", BadgeCounter.formatBadgeText(9))
        assertEquals("42", BadgeCounter.formatBadgeText(42))
        assertEquals("99", BadgeCounter.formatBadgeText(99))
        assertEquals("99+", BadgeCounter.formatBadgeText(100))
        assertEquals("99+", BadgeCounter.formatBadgeText(500))
    }
}
