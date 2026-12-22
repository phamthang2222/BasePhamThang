package com.phamthang.launcher.badge

import kotlinx.coroutines.flow.StateFlow

interface BadgeNotificationRepository {

    val appConfigs: StateFlow<Map<String, AppBadgeConfig>>

    val badgeCounts: StateFlow<Map<String, Int>>

    val isAccessGranted: StateFlow<Boolean>

    fun refreshAccessStatus(): Boolean

    fun configFor(packageName: String): AppBadgeConfig

    suspend fun setAppEnabled(packageName: String, enabled: Boolean): Result<Unit>

    suspend fun setBucketEnabled(
        packageName: String,
        bucket: NotificationBucket,
        enabled: Boolean,
    ): Result<Unit>

    fun updateActiveNotifications(notifications: List<ActiveNotificationInfo>)
}
