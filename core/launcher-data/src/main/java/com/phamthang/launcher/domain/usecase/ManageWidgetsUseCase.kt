package com.phamthang.launcher.domain.usecase

import android.net.Uri
import com.phamthang.launcher.common.IdGenerator
import com.phamthang.launcher.domain.model.calendar.CalendarState
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.domain.model.weather.WeatherState
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.repository.CalendarRepository
import com.phamthang.launcher.domain.repository.WeatherRepository
import com.phamthang.launcher.domain.repository.WidgetPrefsRepository
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Điều phối tạo/xoá ảnh widget, gán theme widget mới và tải dữ liệu Thời tiết / Lịch. */
class ManageWidgetsUseCase @Inject constructor(
    private val themeRepository: LauncherThemeRepository,
    private val widgetPrefsRepository: WidgetPrefsRepository,
    private val calendarRepository: CalendarRepository,
    private val weatherRepository: WeatherRepository,
    private val idGenerator: IdGenerator,
) {
    val weatherState: StateFlow<WeatherState> get() = weatherRepository.state

    /** Sinh key mới bằng [idGenerator] và gán theme đang áp dụng trước khi widget được đưa lên Home. */
    suspend fun addWidget(kind: WidgetKind): String {
        val key = HomeWidget.createKey(kind, idGenerator.newId().take(WIDGET_ID_LENGTH))
        themeRepository.assignThemeToNewWidget(key)
        return key
    }

    /** Xoá file ảnh cục bộ của mọi widget Ảnh nằm trong [keys] và trả về tập key đã xoá. */
    suspend fun removePhotos(keys: Collection<String>): Set<String> {
        val photoKeys = keys.filterTo(linkedSetOf()) { HomeWidget.parse(it)?.kind == WidgetKind.PHOTO }
        photoKeys.forEach { widgetPrefsRepository.removePhoto(it) }
        return photoKeys
    }

    suspend fun removePhoto(widgetKey: String) {
        if (HomeWidget.parse(widgetKey)?.kind == WidgetKind.PHOTO) {
            widgetPrefsRepository.removePhoto(widgetKey)
        }
    }

    suspend fun setWidgetPhoto(widgetKey: String, uri: Uri): String? =
        widgetPrefsRepository.saveWidgetPhoto(widgetKey, uri)

    suspend fun refreshCalendar(
        limit: Int = CALENDAR_EVENT_LIMIT,
        windowMillis: Long = CALENDAR_WINDOW_MS,
    ): CalendarState {
        val hasPermission = calendarRepository.hasPermission()
        val events = if (hasPermission) {
            calendarRepository.upcomingEvents(limit, windowMillis).getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return CalendarState(hasPermission, events)
    }

    suspend fun refreshWeather(force: Boolean): Result<Unit> = weatherRepository.refresh(force)

    suspend fun searchWeatherPlaces(query: String): Result<List<WeatherPlace>> =
        weatherRepository.searchPlaces(query)

    suspend fun setWeatherPlace(place: WeatherPlace?): Result<Unit> =
        weatherRepository.setPlace(place)

    fun hasWidget(layout: HomeLayout, kind: WidgetKind): Boolean =
        layout.pages.any { page -> page.any { HomeWidget.parse(it.key)?.kind == kind } }

    companion object {
        const val WIDGET_ID_LENGTH = 8
        const val CALENDAR_EVENT_LIMIT = 3
        const val CALENDAR_WINDOW_MS = 2L * 24L * 60L * 60L * 1000L
    }
}
