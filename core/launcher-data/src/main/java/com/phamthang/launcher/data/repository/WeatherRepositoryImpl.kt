package com.phamthang.launcher.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.phamthang.launcher.data.remote.weather.OpenMeteoApi
import com.phamthang.launcher.data.local.prefs.WeatherPlaceCacheDto
import com.phamthang.launcher.data.local.prefs.WeatherReportCacheDto
import com.phamthang.launcher.data.local.prefs.toDto
import com.phamthang.launcher.common.LauncherGson
import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.domain.model.weather.WeatherReport
import com.phamthang.launcher.domain.model.weather.WeatherState
import com.phamthang.launcher.domain.model.weather.WeatherStatus
import com.phamthang.launcher.data.mapper.WeatherMapper
import com.phamthang.launcher.common.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import com.phamthang.launcher.domain.repository.DeviceLocationProvider
import com.phamthang.launcher.domain.repository.WeatherRepository

/**
 * Thời tiết cho widget: Open-Meteo theo thành phố đã chọn hoặc vị trí máy.
 * Lưu bản tải gần nhất trong SharedPreferences để mở máy không có mạng vẫn thấy số liệu cũ,
 * và chỉ tải lại sau [REFRESH_INTERVAL_MS] để không gọi mạng mỗi lần về màn Home.
 */
internal class WeatherRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: OpenMeteoApi,
    private val locationProvider: DeviceLocationProvider,
    @LauncherGson private val gson: Gson,
) : WeatherRepository {

    private val mutex = Mutex()
    private var loaded = false

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _state = MutableStateFlow(WeatherState())
    override val state: StateFlow<WeatherState> = _state.asStateFlow()

    override suspend fun refresh(force: Boolean): Result<Unit> = mutex.withLock {
        ensureLoaded()
        val current = _state.value
        val report = current.report
        val fresh = report != null && System.currentTimeMillis() - report.fetchedAtMillis < REFRESH_INTERVAL_MS
        if (!force && fresh && current.status == WeatherStatus.READY) return@withLock Result.success(Unit)

        val manual = current.manualPlace
        val coordinates = manual?.let { it.latitude to it.longitude } ?: locationProvider.currentLocation()
        if (coordinates == null) {
            // Không có thành phố và không có vị trí: báo widget để người dùng chọn (giữ số liệu cũ nếu có).
            _state.update { it.copy(status = WeatherStatus.NEEDS_LOCATION) }
            return@withLock Result.success(Unit)
        }
        if (report == null) _state.update { it.copy(status = WeatherStatus.LOADING) }

        suspendRunCatching {
            val dto = api.forecast(coordinates.first, coordinates.second)
            val name = manual?.name ?: locationProvider.placeName(coordinates.first, coordinates.second)
            WeatherMapper.toReport(dto, name, System.currentTimeMillis()) ?: error("Invalid forecast response")
        }.onSuccess { newReport ->
            _state.update { it.copy(status = WeatherStatus.READY, report = newReport) }
            saveReport(newReport)
        }.onFailure {
            _state.update { it.copy(status = WeatherStatus.ERROR) }
        }.map { }
    }

    override suspend fun searchPlaces(query: String): Result<List<WeatherPlace>> = suspendRunCatching {
        val text = query.trim()
        if (text.length < MIN_QUERY_LENGTH) return@suspendRunCatching emptyList()
        WeatherMapper.toPlaces(api.searchPlaces(name = text, language = Locale.getDefault().language))
    }

    override suspend fun setPlace(place: WeatherPlace?): Result<Unit> {
        val saved = mutex.withLock {
            ensureLoaded()
            suspendRunCatching {
                withContext(Dispatchers.IO) {
                    prefs.edit(commit = true) {
                        if (place == null) remove(KEY_PLACE) else putString(KEY_PLACE, gson.toJson(place.toDto()))
                        remove(KEY_REPORT)
                    }
                }
                _state.value = WeatherState(status = WeatherStatus.LOADING, manualPlace = place)
            }
        }
        return saved.fold(
            onSuccess = { refresh(force = true) },
            onFailure = { Result.failure(it) },
        )
    }

    /** Đọc thành phố đã chọn và số liệu đã lưu, một lần duy nhất (gọi khi đang giữ [mutex]). */
    private suspend fun ensureLoaded() {
        if (loaded) return
        loaded = true
        val restored = withContext(Dispatchers.IO) {
            runCatching {
                val place = prefs.getString(KEY_PLACE, null)?.let {
                    gson.fromJson(it, WeatherPlaceCacheDto::class.java)?.toDomain()
                }
                val report = prefs.getString(KEY_REPORT, null)?.let {
                    gson.fromJson(it, WeatherReportCacheDto::class.java)?.toDomain()
                }
                WeatherState(
                    status = if (report != null) WeatherStatus.READY else WeatherStatus.LOADING,
                    report = report,
                    manualPlace = place,
                )
            }.getOrNull()
        }
        if (restored != null) _state.value = restored
    }

    /** Lưu số liệu vừa tải để lần sau mở lên có ngay. */
    private suspend fun saveReport(report: WeatherReport) = withContext(Dispatchers.IO) {
        runCatching { prefs.edit(commit = true) { putString(KEY_REPORT, gson.toJson(report.toDto())) } }
    }

    private companion object {
        const val PREFS_NAME = "launcher_weather"
        const val KEY_PLACE = "place"
        const val KEY_REPORT = "report"
        const val REFRESH_INTERVAL_MS = 30 * 60 * 1000L
        const val MIN_QUERY_LENGTH = 2
    }
}
