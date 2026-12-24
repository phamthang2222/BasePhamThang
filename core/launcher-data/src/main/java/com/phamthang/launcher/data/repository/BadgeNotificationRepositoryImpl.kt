package com.phamthang.launcher.data.repository

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.phamthang.launcher.common.ApplicationScope
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.data.local.prefs.AppBadgeConfigDto
import com.phamthang.launcher.data.local.prefs.toDto
import com.phamthang.launcher.common.LauncherGson
import com.phamthang.launcher.common.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import com.phamthang.launcher.domain.model.badge.ActiveNotificationInfo
import com.phamthang.launcher.domain.model.badge.AppBadgeConfig
import com.phamthang.launcher.domain.model.badge.BadgeCounter
import com.phamthang.launcher.domain.model.badge.NotificationBucket
import com.phamthang.launcher.domain.repository.BadgeNotificationRepository

internal class BadgeNotificationRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @LauncherGson private val gson: Gson,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BadgeNotificationRepository {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // Strict one-way lock order: stateMutex -> stateLock.
    private val stateMutex = Mutex()
    private val stateLock = Any()

    @Volatile
    private var isLoaded = false

    private val _appConfigs = MutableStateFlow<Map<String, AppBadgeConfig>>(emptyMap())
    override val appConfigs: StateFlow<Map<String, AppBadgeConfig>> = _appConfigs.asStateFlow()

    private var activeNotifications: List<ActiveNotificationInfo> = emptyList()

    private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    override val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

    private val _isAccessGranted = MutableStateFlow(false)
    override val isAccessGranted: StateFlow<Boolean> = _isAccessGranted.asStateFlow()

    init {
        applicationScope.launch(ioDispatcher) { ensureLoaded() }
        applicationScope.launch(ioDispatcher) { refreshAccessStatus() }
    }

    override suspend fun refreshAccessStatus(): Boolean = withContext(ioDispatcher) {
        val granted = checkAccessGranted()
        _isAccessGranted.value = granted
        granted
    }

    override fun configFor(packageName: String): AppBadgeConfig =
        _appConfigs.value[packageName] ?: AppBadgeConfig()

    override suspend fun setAppEnabled(packageName: String, enabled: Boolean): Result<Unit> =
        updateConfig(packageName) { current -> current.copy(enabled = enabled) }

    override suspend fun toggleAppEnabled(packageName: String): Result<Unit> =
        updateConfig(packageName) { current -> current.copy(enabled = !current.enabled) }

    override suspend fun setBucketEnabled(
        packageName: String,
        bucket: NotificationBucket,
        enabled: Boolean,
    ): Result<Unit> = updateConfig(packageName) { current ->
        val nextBuckets = if (enabled) current.buckets + bucket else current.buckets - bucket
        current.copy(buckets = nextBuckets)
    }

    override suspend fun toggleBucket(
        packageName: String,
        bucket: NotificationBucket,
    ): Result<Unit> = updateConfig(packageName) { current ->
        if (!current.enabled) return@updateConfig null
        val nextBuckets = if (bucket in current.buckets) current.buckets - bucket else current.buckets + bucket
        current.copy(buckets = nextBuckets)
    }

    override fun updateActiveNotifications(notifications: List<ActiveNotificationInfo>) {
        synchronized(stateLock) {
            activeNotifications = notifications
            _badgeCounts.value = BadgeCounter.computeCounts(notifications, _appConfigs.value)
        }
    }

    private suspend fun ensureLoaded() {
        if (isLoaded) return
        withContext(ioDispatcher) {
            stateMutex.withLock { ensureLoadedLocked() }
        }
    }

    private fun ensureLoadedLocked() {
        if (isLoaded) return
        val loaded = readConfigs()
        synchronized(stateLock) {
            _appConfigs.value = loaded
            _badgeCounts.value = BadgeCounter.computeCounts(activeNotifications, loaded)
        }
        isLoaded = true
    }

    private suspend fun updateConfig(
        packageName: String,
        transform: (AppBadgeConfig) -> AppBadgeConfig?,
    ): Result<Unit> = withContext(NonCancellable + ioDispatcher) {
        suspendRunCatching {
            stateMutex.withLock {
                ensureLoadedLocked()
                val currentMap = _appConfigs.value
                val current = currentMap[packageName] ?: AppBadgeConfig()
                val updated = transform(current) ?: return@withLock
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
            val dtoMap = configs.mapValues { (_, config) -> config.toDto() }
            editor.putString(KEY_APP_CONFIGS, gson.toJson(dtoMap))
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
        val target = ComponentName(context.packageName, LISTENER_CLASS_NAME)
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
        val type = object : TypeToken<Map<String, AppBadgeConfigDto?>>() {}.type
        val dtoMap: Map<String, AppBadgeConfigDto?>? = gson.fromJson(json, type)
        dtoMap.orEmpty().mapNotNull { (pkg, dto) ->
            if (pkg.isBlank() || dto == null) return@mapNotNull null
            val config = dto.toDomain()
            if (BadgeCounter.isDefaultConfig(config)) null else pkg to config
        }.toMap()
    }.getOrDefault(emptyMap())

    companion object {
        const val PREFS_NAME = "launcher_badge_notifications"
        private const val KEY_APP_CONFIGS = "app_configs_json"
        private const val ENABLED_NOTIFICATION_LISTENERS = "enabled_notification_listeners"
        private const val LISTENER_CLASS_NAME = "com.phamthang.launcher.badge.LauncherNotificationListenerService"
    }
}
