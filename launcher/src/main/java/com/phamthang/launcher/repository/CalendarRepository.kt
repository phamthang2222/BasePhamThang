package com.phamthang.launcher.repository

import com.phamthang.launcher.model.CalendarEvent

/** Sự kiện trong Lịch của máy, dùng cho widget Lịch. */
interface CalendarRepository {
    /** Đã được cấp quyền đọc lịch chưa. */
    fun hasPermission(): Boolean

    /** Sự kiện chưa kết thúc trong [windowMillis] tới, sắp theo giờ bắt đầu, tối đa [limit]. */
    suspend fun upcomingEvents(limit: Int, windowMillis: Long): Result<List<CalendarEvent>>
}
