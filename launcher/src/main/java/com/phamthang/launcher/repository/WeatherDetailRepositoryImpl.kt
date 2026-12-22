package com.phamthang.launcher.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.phamthang.launcher.data.weather.OpenMeteoApi
import com.phamthang.launcher.model.WeatherDetailReport
import com.phamthang.launcher.utils.WeatherDetailMapper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Fetches detailed weather forecast and air quality in parallel for the current device location,
 * caching the latest report in [SharedPreferences] (`weather_detail_cache`).
 */
class WeatherDetailRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: OpenMeteoApi,
    private val locationProvider: DeviceLocationProvider,
) : WeatherDetailRepository {

    private val gson = Gson()

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun hasLocationPermission(): Boolean = locationProvider.hasPermission()

    override suspend fun loadCached(): WeatherDetailReport? = withContext(Dispatchers.IO) {
        runCatching {
            prefs.getString(KEY_REPORT, null)?.let { json ->
                gson.fromJson(json, WeatherDetailReport::class.java)
            }
        }.getOrNull()
    }

    override suspend fun fetchCurrentLocationWeather(): Result<WeatherDetailReport?> {
        if (!locationProvider.hasPermission()) return Result.success(null)
        val coordinates = locationProvider.currentLocation() ?: return Result.success(null)
        val (latitude, longitude) = coordinates

        return runCatching {
            val (forecastDto, airQualityDto, placeName) = coroutineScope {
                val forecastDeferred = async(Dispatchers.IO) {
                    api.forecastDetail(latitude = latitude, longitude = longitude)
                }
                val airQualityDeferred = async(Dispatchers.IO) {
                    runCatching {
                        api.airQuality(latitude = latitude, longitude = longitude)
                    }.getOrNull()
                }
                val placeDeferred = async(Dispatchers.IO) {
                    runCatching {
                        locationProvider.placeName(latitude, longitude)
                    }.getOrNull()
                }
                Triple(
                    forecastDeferred.await(),
                    airQualityDeferred.await(),
                    placeDeferred.await(),
                )
            }

            val report = WeatherDetailMapper.toReport(
                forecastDto = forecastDto,
                airQualityDto = airQualityDto,
                placeName = placeName,
                nowMillis = System.currentTimeMillis(),
            ) ?: error("Invalid forecast detail response")

            saveCached(report)
            report
        }
    }

    private suspend fun saveCached(report: WeatherDetailReport) = withContext(Dispatchers.IO) {
        runCatching {
            prefs.edit(commit = true) {
                putString(KEY_REPORT, gson.toJson(report))
            }
        }
    }

    private companion object {
        const val PREFS_NAME = "weather_detail_cache"
        const val KEY_REPORT = "weather_detail_report"
    }
}
