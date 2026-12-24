package com.phamthang.launcher.data.local.prefs

import com.google.gson.annotations.SerializedName
import com.phamthang.launcher.domain.model.badge.AppBadgeConfig
import com.phamthang.launcher.domain.model.badge.BadgeCounter
import com.phamthang.launcher.domain.model.badge.NotificationBucket

/** SharedPreferences DTO for [AppBadgeConfig]; buckets are stored by [NotificationBucket.name]. */
internal data class AppBadgeConfigDto(
    @SerializedName("enabled") val enabled: Boolean? = null,
    @SerializedName("buckets") val buckets: List<String?>? = null,
) {
    fun toDomain(): AppBadgeConfig {
        val isEnabled = enabled ?: true
        val parsedBuckets = buckets?.mapNotNull { name ->
            name?.let { value -> NotificationBucket.entries.firstOrNull { it.name == value } }
        }?.toSet() ?: BadgeCounter.ALL_BUCKETS
        return AppBadgeConfig(enabled = isEnabled, buckets = parsedBuckets)
    }
}

internal fun AppBadgeConfig.toDto(): AppBadgeConfigDto = AppBadgeConfigDto(
    enabled = enabled,
    buckets = buckets.map { it.name },
)
