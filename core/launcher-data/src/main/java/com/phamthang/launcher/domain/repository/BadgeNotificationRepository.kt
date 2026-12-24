package com.phamthang.launcher.domain.repository

import kotlinx.coroutines.flow.StateFlow
import com.phamthang.launcher.domain.model.badge.ActiveNotificationInfo
import com.phamthang.launcher.domain.model.badge.AppBadgeConfig
import com.phamthang.launcher.domain.model.badge.NotificationBucket

interface BadgeNotificationRepository {

    val appConfigs: StateFlow<Map<String, AppBadgeConfig>>

    val badgeCounts: StateFlow<Map<String, Int>>

    val isAccessGranted: StateFlow<Boolean>

    suspend fun refreshAccessStatus(): Boolean

    fun configFor(packageName: String): AppBadgeConfig

    suspend fun setAppEnabled(packageName: String, enabled: Boolean): Result<Unit>

    suspend fun toggleAppEnabled(packageName: String): Result<Unit>

    suspend fun setBucketEnabled(
        packageName: String,
        bucket: NotificationBucket,
        enabled: Boolean,
    ): Result<Unit>

    suspend fun toggleBucket(
        packageName: String,
        bucket: NotificationBucket,
    ): Result<Unit>

    fun updateActiveNotifications(notifications: List<ActiveNotificationInfo>)
}
