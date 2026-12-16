package com.phamthang.launcher.repository

import com.phamthang.launcher.model.AppUsage
import kotlinx.coroutines.flow.Flow

interface AppUsageRepository {
    fun observeUsage(): Flow<AppUsage>

    /** Ghi nhận vừa mở app [key] từ launcher. */
    suspend fun markLaunched(key: String): Result<Unit>
}
