package com.phamthang.launcher.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.phamthang.launcher.model.AppUsage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Lưu thống kê mở app trong SharedPreferences riêng của launcher (dữ liệu nhỏ, đọc một lần). */
class AppUsageRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppUsageRepository {

    private val state = MutableStateFlow<AppUsage?>(null)
    private val mutex = Mutex()

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun observeUsage(): Flow<AppUsage> = state.filterNotNull().onStart { ensureLoaded() }

    override suspend fun markLaunched(key: String): Result<Unit> = runCatching {
        ensureLoaded()
        mutex.withLock {
            val current = state.value ?: AppUsage()
            val count = (current.launchCounts[key] ?: 0) + 1
            withContext(Dispatchers.IO) { prefs.edit { putInt(COUNT_PREFIX + key, count) } }
            state.value = current.copy(launchCounts = current.launchCounts + (key to count))
        }
    }

    private suspend fun ensureLoaded() = mutex.withLock {
        if (state.value != null) return@withLock
        state.value = withContext(Dispatchers.IO) {
            runCatching { read() }.getOrDefault(AppUsage(baselineTime = System.currentTimeMillis()))
        }
    }

    private fun read(): AppUsage {
        val baseline = prefs.getLong(KEY_BASELINE, 0L).takeIf { it > 0L }
            ?: System.currentTimeMillis().also { now -> prefs.edit { putLong(KEY_BASELINE, now) } }
        val counts = prefs.all.mapNotNull { (key, value) ->
            if (key.startsWith(COUNT_PREFIX) && value is Int) key.removePrefix(COUNT_PREFIX) to value else null
        }.toMap()
        return AppUsage(baselineTime = baseline, launchCounts = counts)
    }

    private companion object {
        const val PREFS_NAME = "launcher_app_usage"
        const val KEY_BASELINE = "baseline_time"
        const val COUNT_PREFIX = "count:"
    }
}
