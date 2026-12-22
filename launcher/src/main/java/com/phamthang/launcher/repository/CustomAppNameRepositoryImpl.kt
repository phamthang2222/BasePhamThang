package com.phamthang.launcher.repository

import android.content.Context
import android.content.SharedPreferences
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

/**
 * Lưu tên ứng dụng tuỳ chỉnh trong SharedPreferences riêng của launcher (`launcher_custom_app_names`).
 */
@Singleton
class CustomAppNameRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
) : CustomAppNameRepository {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val writeMutex = Mutex()

    private val _customNames = MutableStateFlow(readAll())
    override val customNames: StateFlow<Map<String, String>> = _customNames.asStateFlow()

    override suspend fun rename(
        appKey: String,
        newName: String,
        originalLabel: String,
    ): Result<Unit> {
        val overrideValue = CustomAppNameRepository.normalizeOverride(newName, originalLabel)
        return withContext(NonCancellable + Dispatchers.IO) {
            runCatching {
                writeMutex.withLock {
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
        withContext(NonCancellable + Dispatchers.IO) {
            runCatching {
                writeMutex.withLock {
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
        withContext(NonCancellable + Dispatchers.IO) {
            runCatching {
                writeMutex.withLock {
                    if (_customNames.value.isEmpty() && prefs.all.isEmpty()) return@withLock
                    check(prefs.edit().clear().commit()) {
                        "Failed to clear custom app names"
                    }
                    _customNames.value = emptyMap()
                }
            }
        }

    override fun hasCustomNames(): Boolean = _customNames.value.isNotEmpty()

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
