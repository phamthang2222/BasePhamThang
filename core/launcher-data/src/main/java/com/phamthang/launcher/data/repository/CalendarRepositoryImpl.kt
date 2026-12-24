package com.phamthang.launcher.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.phamthang.launcher.domain.model.calendar.CalendarEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.TimeZone
import javax.inject.Inject
import com.phamthang.launcher.domain.repository.CalendarRepository

/** Đọc sự kiện từ Lịch của máy (CalendarContract.Instances, đã tính sẵn sự kiện lặp lại). */
internal class CalendarRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : CalendarRepository {

    override fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    override suspend fun upcomingEvents(limit: Int, windowMillis: Long): Result<List<CalendarEvent>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!hasPermission()) return@runCatching emptyList()
                val now = System.currentTimeMillis()
                // Sự kiện cả ngày lưu theo UTC: lùi thêm một ngày để không bỏ sót sự kiện hôm nay.
                val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
                    ContentUris.appendId(it, now - DAY_MILLIS)
                    ContentUris.appendId(it, now + windowMillis)
                }.build()
                val events = mutableListOf<CalendarEvent>()
                context.contentResolver.query(
                    uri,
                    PROJECTION,
                    "${CalendarContract.Instances.VISIBLE} = 1",
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC",
                )?.use { cursor ->
                    val offset = TimeZone.getDefault().getOffset(now)
                    while (cursor.moveToNext()) {
                        val allDay = cursor.getInt(INDEX_ALL_DAY) != 0
                        // Đổi sự kiện cả ngày từ nửa đêm UTC sang nửa đêm giờ máy.
                        val shift = if (allDay) -offset.toLong() else 0L
                        val begin = cursor.getLong(INDEX_BEGIN) + shift
                        val end = cursor.getLong(INDEX_END) + shift
                        if (end <= now) continue
                        events.add(
                            CalendarEvent(
                                id = cursor.getLong(INDEX_ID),
                                title = cursor.getString(INDEX_TITLE).orEmpty(),
                                beginMillis = begin,
                                endMillis = end,
                                allDay = allDay,
                                color = cursor.getInt(INDEX_COLOR),
                            )
                        )
                    }
                }
                events.sortedBy { it.beginMillis }.take(limit)
            }
        }

    private companion object {
        const val DAY_MILLIS = 24 * 60 * 60 * 1000L

        val PROJECTION = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR,
        )
        const val INDEX_ID = 0
        const val INDEX_TITLE = 1
        const val INDEX_BEGIN = 2
        const val INDEX_END = 3
        const val INDEX_ALL_DAY = 4
        const val INDEX_COLOR = 5
    }
}
