package com.phamthang.launcher.repository

import com.phamthang.launcher.model.CalendarEvent

interface CalendarRepository {
    fun hasPermission(): Boolean

    /** Sự kiện chưa kết thúc trong [windowMillis] tới, sắp theo giờ bắt đầu, tối đa [limit]. */
    suspend fun upcomingEvents(limit: Int, windowMillis: Long): Result<List<CalendarEvent>>
}
