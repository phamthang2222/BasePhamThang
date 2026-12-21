package com.phamthang.launcher.model

/** Một sự kiện sắp tới trong Lịch của máy, hiện trên widget Lịch. */
data class CalendarEvent(
    val id: Long,
    val title: String,
    val beginMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    /** Màu của lịch chứa sự kiện (ARGB); 0 nếu không có. */
    val color: Int,
)

data class CalendarState(
    val hasPermission: Boolean = false,
    val events: List<CalendarEvent> = emptyList(),
)
