package com.phamthang.launcher.badge

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BadgeNotificationRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : BadgeNotificationRepository {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val gson = Gson()
    private val writeMutex = Mutex()
    private val stateLock = Any()

    private val _appConfigs = MutableStateFlow(readConfigs())
    override val appConfigs: StateFlow<Map<String, AppBadgeConfig>> = _appConfigs.asStateFlow()

    private var activeNotifications: List<ActiveNotificationInfo> = emptyList()

    private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    override val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

    private val _isAccessGranted = MutableStateFlow(checkAccessGranted())
    override val isAccessGranted: StateFlow<Boolean> = _isAccessGranted.asStateFlow()

    override fun refreshAccessStatus(): Boolean {
        val granted = checkAccessGranted()
        _isAccessGranted.value = granted
        return granted
    }

    override fun configFor(packageName: String): AppBadgeConfig =
        _appConfigs.value[packageName] ?: AppBadgeConfig()

    override suspend fun setAppEnabled(packageName: String, enabled: Boolean): Result<Unit> =
        updateConfig(packageName) { current -> current.copy(enabled = enabled) }

    override suspend fun setBucketEnabled(
        packageName: String,
        bucket: NotificationBucket,
        enabled: Boolean,
    ): Result<Unit> = updateConfig(packageName) { current ->
        val nextBuckets = if (enabled) current.buckets + bucket else current.buckets - bucket
        current.copy(buckets = nextBuckets)
    }

    override fun updateActiveNotifications(notifications: List<ActiveNotificationInfo>) {
        synchronized(stateLock) {
            activeNotifications = notifications
            _badgeCounts.value = BadgeCounter.computeCounts(notifications, _appConfigs.value)
        }
    }

    private suspend fun updateConfig(
        packageName: String,
        transform: (AppBadgeConfig) -> AppBadgeConfig,
    ): Result<Unit> = withContext(NonCancellable + Dispatchers.IO) {
        runCatching {
            writeMutex.withLock {
                val currentMap = _appConfigs.value
                val current = currentMap[packageName] ?: AppBadgeConfig()
                val updated = transform(current)
                val nextMap = currentMap.toMutableMap()
                if (BadgeCounter.isDefaultConfig(updated)) {
                    nextMap.remove(packageName)
                } else {
                    nextMap[packageName] = updated
                }
                val immutable = nextMap.toMap()
                if (immutable == currentMap) return@withLock
                persistLocked(immutable)
            }
        }
    }

    private fun persistLocked(configs: Map<String, AppBadgeConfig>) {
        val editor = prefs.edit()
        if (configs.isEmpty()) {
            editor.remove(KEY_APP_CONFIGS)
        } else {
            editor.putString(KEY_APP_CONFIGS, gson.toJson(configs))
        }
        check(editor.commit()) { "Failed to save badge notification configs" }
        synchronized(stateLock) {
            _appConfigs.value = configs
            _badgeCounts.value = BadgeCounter.computeCounts(activeNotifications, configs)
        }
    }

    private fun checkAccessGranted(): Boolean = runCatching {
        val raw = Settings.Secure.getString(
            context.contentResolver,
            ENABLED_NOTIFICATION_LISTENERS,
        ) ?: return@runCatching false
        val target = ComponentName(context, LauncherNotificationListenerService::class.java)
        val flattened = target.flattenToString()
        val shortFlattened = target.flattenToShortString()
        raw.split(':').any { entry ->
            val trimmed = entry.trim()
            if (trimmed == flattened || trimmed == shortFlattened) return@any true
            val parsed = ComponentName.unflattenFromString(trimmed)
            parsed != null &&
                parsed.packageName == target.packageName &&
                parsed.className == target.className
        }
    }.getOrDefault(false)

    private fun readConfigs(): Map<String, AppBadgeConfig> = runCatching {
        val json = prefs.getString(KEY_APP_CONFIGS, null) ?: return emptyMap()
        val type = object : TypeToken<Map<String, RawAppBadgeConfig?>>() {}.type
        val rawMap: Map<String, RawAppBadgeConfig?>? = gson.fromJson(json, type)
        rawMap.orEmpty().mapNotNull { (pkg, raw) ->
            if (pkg.isBlank() || raw == null) return@mapNotNull null
            val enabled = raw.enabled ?: true
            val buckets = raw.buckets?.mapNotNull { name ->
                name?.let { value -> NotificationBucket.entries.firstOrNull { it.name == value } }
            }?.toSet() ?: BadgeCounter.ALL_BUCKETS
            val config = AppBadgeConfig(enabled = enabled, buckets = buckets)
            if (BadgeCounter.isDefaultConfig(config)) null else pkg to config
        }.toMap()
    }.getOrDefault(emptyMap())

    private data class RawAppBadgeConfig(
        val enabled: Boolean? = null,
        val buckets: List<String?>? = null,
    )

    companion object {
        const val PREFS_NAME = "launcher_badge_notifications"
        private const val KEY_APP_CONFIGS = "app_configs_json"
        private const val ENABLED_NOTIFICATION_LISTENERS = "enabled_notification_listeners"
    }
}
