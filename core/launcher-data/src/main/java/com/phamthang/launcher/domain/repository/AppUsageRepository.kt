package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.app.AppUsage
import kotlinx.coroutines.flow.Flow

/** Thống kê mở app: dùng cho chấm "app mới" và nhóm Gợi ý. */
interface AppUsageRepository {
    /** Thống kê hiện tại, phát lại mỗi khi mở thêm app. */
    fun observeUsage(): Flow<AppUsage>

    /** Ghi nhận vừa mở app [key] từ launcher. */
    suspend fun markLaunched(key: String): Result<Unit>
}
