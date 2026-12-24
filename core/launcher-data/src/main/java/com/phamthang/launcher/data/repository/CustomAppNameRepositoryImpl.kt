package com.phamthang.launcher.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.phamthang.launcher.common.ApplicationScope
import com.phamthang.launcher.common.IoDispatcher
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
import com.phamthang.launcher.domain.repository.CustomAppNameRepository

/**
 * Lưu tên ứng dụng tuỳ chỉnh trong SharedPreferences riêng của launcher (`launcher_custom_app_names`).
 */
internal class CustomAppNameRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CustomAppNameRepository {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val stateMutex = Mutex()

    @Volatile
    private var isLoaded = false

    private val _customNames = MutableStateFlow<Map<String, String>>(emptyMap())
    override val customNames: StateFlow<Map<String, String>> = _customNames.asStateFlow()

    init {
        applicationScope.launch(ioDispatcher) { ensureLoaded() }
    }

    override suspend fun rename(
        appKey: String,
        newName: String,
        originalLabel: String,
    ): Result<Unit> {
        val overrideValue = CustomAppNameRepository.normalizeOverride(newName, originalLabel)
        return withContext(NonCancellable + ioDispatcher) {
            suspendRunCatching {
                stateMutex.withLock {
                    ensureLoadedLocked()
                    val next = _customNames.value.toMutableMap()
                    if (overrideValue == null) {
                        if (next.remove(appKey) == null) return@withLock
                        check(prefs.edit().remove(appKey).commit()) {
                            "Failed to remove custom app name for $appKey"
                        }
                    } else {
                        if (next[appKey] == overrideValue) return@withLock
                        check(prefs.edit().putString(appKey, overrideValue).commit()) {
                            "Failed to save custom app name for $appKey"
                        }
                        next[appKey] = overrideValue
                    }
                    _customNames.value = next.toMap()
                }
            }
        }
    }

    override suspend fun reset(appKey: String): Result<Unit> =
        withContext(NonCancellable + ioDispatcher) {
            suspendRunCatching {
                stateMutex.withLock {
                    ensureLoadedLocked()
                    val next = _customNames.value.toMutableMap()
                    if (next.remove(appKey) == null) return@withLock
                    check(prefs.edit().remove(appKey).commit()) {
                        "Failed to reset custom app name for $appKey"
                    }
                    _customNames.value = next.toMap()
                }
            }
        }

    override suspend fun resetAll(): Result<Unit> =
        withContext(NonCancellable + ioDispatcher) {
            suspendRunCatching {
                stateMutex.withLock {
                    ensureLoadedLocked()
                    if (_customNames.value.isEmpty() && prefs.all.isEmpty()) return@withLock
                    check(prefs.edit().clear().commit()) {
                        "Failed to clear custom app names"
                    }
                    _customNames.value = emptyMap()
                }
            }
        }

    override fun hasCustomNames(): Boolean = _customNames.value.isNotEmpty()

    private suspend fun ensureLoaded() {
        if (isLoaded) return
        withContext(ioDispatcher) {
            stateMutex.withLock { ensureLoadedLocked() }
        }
    }

    private fun ensureLoadedLocked() {
        if (isLoaded) return
        _customNames.value = readAll()
        isLoaded = true
    }

    private fun readAll(): Map<String, String> =
        runCatching {
            prefs.all.mapNotNull { (key, value) ->
                val label = (value as? String)?.trim()?.takeIf { it.isNotEmpty() }
                if (label != null) key to label else null
            }.toMap()
        }.getOrDefault(emptyMap())

    companion object {
        const val PREFS_NAME = "launcher_custom_app_names"
    }
}
