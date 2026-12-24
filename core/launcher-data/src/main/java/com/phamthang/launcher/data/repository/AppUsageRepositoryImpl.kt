package com.phamthang.launcher.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.phamthang.launcher.domain.model.app.AppUsage
import com.phamthang.launcher.common.suspendRunCatching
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
import com.phamthang.launcher.domain.repository.AppUsageRepository

/** Lưu thống kê mở app trong SharedPreferences riêng của launcher (dữ liệu nhỏ, đọc một lần). */
internal class AppUsageRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppUsageRepository {

    private val state = MutableStateFlow<AppUsage?>(null)
    private val mutex = Mutex()

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun observeUsage(): Flow<AppUsage> = state.filterNotNull().onStart { ensureLoaded() }

    override suspend fun markLaunched(key: String): Result<Unit> = suspendRunCatching {
        ensureLoaded()
        mutex.withLock {
            val current = state.value ?: AppUsage()
            val count = (current.launchCounts[key] ?: 0) + 1
            // Ghi ngay ở luồng nền (commit) thay vì apply(): Activity sắp dừng để mở app,
            // mà apply() có thể bắt luồng chính chờ ghi xong ở onStop (nguy cơ ANR).
            withContext(Dispatchers.IO) { prefs.edit(commit = true) { putInt(COUNT_PREFIX + key, count) } }
            state.value = current.copy(launchCounts = current.launchCounts + (key to count))
        }
    }

    /** Đọc từ bộ nhớ một lần duy nhất; đọc lỗi thì coi như chưa mở app nào. */
    private suspend fun ensureLoaded() = mutex.withLock {
        if (state.value != null) return@withLock
        state.value = withContext(Dispatchers.IO) {
            runCatching { read() }.getOrDefault(AppUsage(baselineTime = System.currentTimeMillis()))
        }
    }

    /** Đọc thống kê đã lưu; lần chạy đầu tiên thì ghi lại mốc thời gian để phân biệt app mới cài sau đó. */
    private fun read(): AppUsage {
        val baseline = prefs.getLong(KEY_BASELINE, 0L).takeIf { it > 0L }
            ?: System.currentTimeMillis().also { now -> prefs.edit(commit = true) { putLong(KEY_BASELINE, now) } }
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
