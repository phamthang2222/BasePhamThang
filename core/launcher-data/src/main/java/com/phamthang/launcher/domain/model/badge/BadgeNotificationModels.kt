package com.phamthang.launcher.domain.model.badge

enum class NotificationBucket {
    REAL_TIME,
    CONVERSATIONS,
    NOTIFICATIONS,
    SILENT,
}

data class AppBadgeConfig(
    val enabled: Boolean = true,
    val buckets: Set<NotificationBucket> = NotificationBucket.entries.toSet(),
)

data class ActiveNotificationInfo(
    val key: String,
    val packageName: String,
    val bucket: NotificationBucket,
)

/** Pure JVM badge counting and formatting helpers. */
object BadgeCounter {

    val ALL_BUCKETS: Set<NotificationBucket> = NotificationBucket.entries.toSet()

    fun isDefaultConfig(config: AppBadgeConfig): Boolean =
        config.enabled && config.buckets == ALL_BUCKETS

    fun computeCounts(
        notifications: List<ActiveNotificationInfo>,
        configs: Map<String, AppBadgeConfig>,
    ): Map<String, Int> {
        if (notifications.isEmpty()) return emptyMap()
        val counts = mutableMapOf<String, Int>()
        val seenKeys = mutableSetOf<String>()
        notifications.forEach { info ->
            if (!seenKeys.add(info.key)) return@forEach
            val config = configs[info.packageName] ?: AppBadgeConfig()
            if (!config.enabled || info.bucket !in config.buckets) return@forEach
            counts[info.packageName] = (counts[info.packageName] ?: 0) + 1
        }
        return counts.toMap()
    }

    fun formatBadgeText(count: Int): String =
        if (count > MAX_DISPLAY_COUNT) "$MAX_DISPLAY_COUNT+" else count.toString()

    private const val MAX_DISPLAY_COUNT = 99
}
