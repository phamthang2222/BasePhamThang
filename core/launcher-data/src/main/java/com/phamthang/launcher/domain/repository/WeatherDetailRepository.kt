package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.weather.WeatherDetailReport

/** Repository providing detailed current-location weather and air quality data. */
interface WeatherDetailRepository {
    /** Returns true if location permission (coarse or fine) is currently granted. */
    fun hasLocationPermission(): Boolean

    /** Loads the last cached [WeatherDetailReport] from local storage, or null if none exists. */
    suspend fun loadCached(): WeatherDetailReport?

    /**
     * Fetches fresh forecast and air quality data for the device's current location.
     * Returns `Result.success(null)` when location permission is missing or location is unavailable.
     */
    suspend fun fetchCurrentLocationWeather(): Result<WeatherDetailReport?>
}
