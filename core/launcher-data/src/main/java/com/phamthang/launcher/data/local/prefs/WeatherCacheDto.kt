package com.phamthang.launcher.data.local.prefs

import com.google.gson.annotations.SerializedName
import com.phamthang.launcher.domain.model.weather.HourlyWeather
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.domain.model.weather.WeatherReport

/** SharedPreferences DTO for [WeatherPlace]; field names preserve legacy JSON compatibility. */
internal data class WeatherPlaceCacheDto(
    @SerializedName("name") val name: String? = null,
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("region") val region: String? = null,
) {
    fun toDomain(): WeatherPlace? {
        val placeName = name ?: return null
        val lat = latitude ?: return null
        val lon = longitude ?: return null
        return WeatherPlace(
            name = placeName,
            latitude = lat,
            longitude = lon,
            region = region,
        )
    }
}

/** SharedPreferences DTO for [HourlyWeather]; field names preserve legacy JSON compatibility. */
internal data class HourlyWeatherCacheDto(
    @SerializedName("timeMillis") val timeMillis: Long? = null,
    @SerializedName("temperature") val temperature: Int? = null,
    @SerializedName("condition") val condition: String? = null,
    @SerializedName("isDay") val isDay: Boolean? = null,
) {
    fun toDomain(): HourlyWeather? {
        val time = timeMillis ?: return null
        val temp = temperature ?: return null
        val cond = condition?.let { value ->
            WeatherCondition.entries.firstOrNull { it.name == value }
        } ?: return null
        val day = isDay ?: return null
        return HourlyWeather(
            timeMillis = time,
            temperature = temp,
            condition = cond,
            isDay = day,
        )
    }
}

/** SharedPreferences DTO for [WeatherReport]; returns null on incomplete/corrupt cache entries. */
internal data class WeatherReportCacheDto(
    @SerializedName("placeName") val placeName: String? = null,
    @SerializedName("temperature") val temperature: Int? = null,
    @SerializedName("condition") val condition: String? = null,
    @SerializedName("isDay") val isDay: Boolean? = null,
    @SerializedName("high") val high: Int? = null,
    @SerializedName("low") val low: Int? = null,
    @SerializedName("hourly") val hourly: List<HourlyWeatherCacheDto?>? = null,
    @SerializedName("fetchedAtMillis") val fetchedAtMillis: Long? = null,
) {
    fun toDomain(): WeatherReport? {
        val temp = temperature ?: return null
        val cond = condition?.let { value ->
            WeatherCondition.entries.firstOrNull { it.name == value }
        } ?: return null
        val day = isDay ?: return null
        val highTemp = high ?: return null
        val lowTemp = low ?: return null
        val hourlyPoints = hourly?.mapNotNull { it?.toDomain() } ?: return null
        val fetchedAt = fetchedAtMillis ?: return null
        return WeatherReport(
            placeName = placeName,
            temperature = temp,
            condition = cond,
            isDay = day,
            high = highTemp,
            low = lowTemp,
            hourly = hourlyPoints,
            fetchedAtMillis = fetchedAt,
        )
    }
}

internal fun WeatherPlace.toDto(): WeatherPlaceCacheDto = WeatherPlaceCacheDto(
    name = name,
    latitude = latitude,
    longitude = longitude,
    region = region,
)

internal fun HourlyWeather.toDto(): HourlyWeatherCacheDto = HourlyWeatherCacheDto(
    timeMillis = timeMillis,
    temperature = temperature,
    condition = condition.name,
    isDay = isDay,
)

internal fun WeatherReport.toDto(): WeatherReportCacheDto = WeatherReportCacheDto(
    placeName = placeName,
    temperature = temperature,
    condition = condition.name,
    isDay = isDay,
    high = high,
    low = low,
    hourly = hourly.map { it.toDto() },
    fetchedAtMillis = fetchedAtMillis,
)
