package com.phamthang.launcher.data.remote.weather

import com.google.gson.annotations.SerializedName

/** Detailed Open-Meteo forecast DTO; mapped to domain models via [com.phamthang.launcher.utils.WeatherDetailMapper]. */
internal data class ForecastDetailDto(
    @SerializedName("utc_offset_seconds") val utcOffsetSeconds: Int? = null,
    @SerializedName("current") val current: CurrentDetailDto? = null,
    @SerializedName("hourly") val hourly: HourlyDetailDto? = null,
    @SerializedName("daily") val daily: DailyDetailDto? = null,
)

internal data class CurrentDetailDto(
    @SerializedName("time") val time: Long? = null,
    @SerializedName("temperature_2m") val temperature: Double? = null,
    @SerializedName("relative_humidity_2m") val relativeHumidity: Int? = null,
    @SerializedName("apparent_temperature") val apparentTemperature: Double? = null,
    @SerializedName("is_day") val isDay: Int? = null,
    @SerializedName("precipitation") val precipitation: Double? = null,
    @SerializedName("rain") val rain: Double? = null,
    @SerializedName("weather_code") val weatherCode: Int? = null,
    @SerializedName("cloud_cover") val cloudCover: Int? = null,
    @SerializedName("surface_pressure") val surfacePressure: Double? = null,
    @SerializedName("wind_speed_10m") val windSpeed: Double? = null,
    @SerializedName("wind_direction_10m") val windDirection: Int? = null,
    @SerializedName("wind_gusts_10m") val windGusts: Double? = null,
)

internal data class HourlyDetailDto(
    @SerializedName("time") val time: List<Long>? = null,
    @SerializedName("temperature_2m") val temperature: List<Double?>? = null,
    @SerializedName("weather_code") val weatherCode: List<Int?>? = null,
    @SerializedName("is_day") val isDay: List<Int?>? = null,
    @SerializedName("precipitation_probability") val precipitationProbability: List<Int?>? = null,
    @SerializedName("visibility") val visibility: List<Double?>? = null,
    @SerializedName("dew_point_2m") val dewPoint: List<Double?>? = null,
    @SerializedName("uv_index") val uvIndex: List<Double?>? = null,
)

internal data class DailyDetailDto(
    @SerializedName("time") val time: List<Long>? = null,
    @SerializedName("weather_code") val weatherCode: List<Int?>? = null,
    @SerializedName("temperature_2m_max") val temperatureMax: List<Double?>? = null,
    @SerializedName("temperature_2m_min") val temperatureMin: List<Double?>? = null,
    @SerializedName("sunrise") val sunrise: List<Long?>? = null,
    @SerializedName("sunset") val sunset: List<Long?>? = null,
    @SerializedName("uv_index_max") val uvIndexMax: List<Double?>? = null,
    @SerializedName("precipitation_probability_max") val precipitationProbabilityMax: List<Int?>? = null,
)

/** Open-Meteo Air Quality API response DTO. */
internal data class AirQualityDto(
    @SerializedName("current") val current: CurrentAirQualityDto? = null,
)

internal data class CurrentAirQualityDto(
    @SerializedName("time") val time: Long? = null,
    @SerializedName("us_aqi") val usAqi: Int? = null,
    @SerializedName("pm2_5") val pm25: Double? = null,
    @SerializedName("pm10") val pm10: Double? = null,
    @SerializedName("ozone") val ozone: Double? = null,
    @SerializedName("sulphur_dioxide") val sulphurDioxide: Double? = null,
    @SerializedName("carbon_monoxide") val carbonMonoxide: Double? = null,
    @SerializedName("nitrogen_dioxide") val nitrogenDioxide: Double? = null,
    @SerializedName("uv_index") val uvIndex: Double? = null,
)
