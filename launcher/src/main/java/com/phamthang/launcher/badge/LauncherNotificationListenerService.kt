package com.phamthang.launcher.badge

import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import com.phamthang.launcher.domain.model.badge.ActiveNotificationInfo
import com.phamthang.launcher.domain.model.badge.NotificationBucket
import com.phamthang.launcher.domain.repository.BadgeNotificationRepository

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface BadgeListenerEntryPoint {
    fun badgeRepository(): BadgeNotificationRepository
}

class LauncherNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        syncNotifications()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        syncNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        syncNotifications()
    }

    override fun onListenerDisconnected() {
        badgeRepository()?.updateActiveNotifications(emptyList())
        super.onListenerDisconnected()
    }

    private fun syncNotifications() {
        val repository = badgeRepository() ?: return
        val raw = runCatching { activeNotifications }.getOrNull() ?: return
        val rankingMap = runCatching { currentRanking }.getOrNull()
        val ownPackage = applicationContext.packageName
        val mapped = raw.mapNotNull { sbn ->
            val notification = sbn?.notification ?: return@mapNotNull null
            if (sbn.packageName == ownPackage) return@mapNotNull null
            if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return@mapNotNull null
            val ranking = Ranking()
            val hasRanking = rankingMap?.getRanking(sbn.key, ranking) == true
            val bucket = classifyBucket(notification, ranking, hasRanking)
            ActiveNotificationInfo(
                key = sbn.key,
                packageName = sbn.packageName,
                bucket = bucket,
            )
        }
        repository.updateActiveNotifications(mapped)
    }

    private fun classifyBucket(
        notification: Notification,
        ranking: Ranking,
        hasRanking: Boolean,
    ): NotificationBucket {
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        if (isOngoing || notification.category in REAL_TIME_CATEGORIES) {
            return NotificationBucket.REAL_TIME
        }
        val isConversation = notification.category == Notification.CATEGORY_MESSAGE ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notification.shortcutId != null) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasRanking && ranking.isConversation)
        if (isConversation) {
            return NotificationBucket.CONVERSATIONS
        }
        if (isSilent(notification, ranking, hasRanking)) {
            return NotificationBucket.SILENT
        }
        return NotificationBucket.NOTIFICATIONS
    }

    @Suppress("DEPRECATION")
    private fun isSilent(
        notification: Notification,
        ranking: Ranking,
        hasRanking: Boolean,
    ): Boolean {
        val lowImportance = hasRanking && ranking.importance <= NotificationManager.IMPORTANCE_LOW
        val groupSummaryAlert = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            notification.groupAlertBehavior == Notification.GROUP_ALERT_SUMMARY
        val lowPriority = notification.priority <= Notification.PRIORITY_LOW
        return lowImportance || groupSummaryAlert || lowPriority
    }

    private fun badgeRepository(): BadgeNotificationRepository? = runCatching {
        EntryPointAccessors.fromApplication(
            applicationContext,
            BadgeListenerEntryPoint::class.java,
        ).badgeRepository()
    }.getOrNull()

    private companion object {
        val REAL_TIME_CATEGORIES = setOf(
            Notification.CATEGORY_CALL,
            Notification.CATEGORY_NAVIGATION,
            Notification.CATEGORY_ALARM,
            Notification.CATEGORY_PROGRESS,
        )
    }
}
