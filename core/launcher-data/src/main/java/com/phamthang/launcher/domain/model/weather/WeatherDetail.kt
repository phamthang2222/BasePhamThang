package com.phamthang.launcher.domain.model.weather

/** Single hourly forecast entry for the Weather Home screen. */
data class HourlyDetailPoint(
    val timeMillis: Long,
    val temperature: Int,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val precipitationProbability: Int? = null,
)

/** Single daily forecast entry for the 7-day forecast list. */
data class DailyDetailPoint(
    val timeMillis: Long,
    val condition: WeatherCondition,
    val temperatureMax: Int,
    val temperatureMin: Int,
    val precipitationProbability: Int? = null,
    val sunriseMillis: Long? = null,
    val sunsetMillis: Long? = null,
    val uvIndexMax: Double? = null,
)

/** Current air quality metrics mapped from Open-Meteo Air Quality API. */
data class AirQualityReport(
    val usAqi: Int? = null,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val ozone: Double? = null,
    val sulphurDioxide: Double? = null,
    val carbonMonoxide: Double? = null,
    val nitrogenDioxide: Double? = null,
    val uvIndex: Double? = null,
)

/** Complete weather detail domain model for the Weather Home screen. */
data class WeatherDetailReport(
    val placeName: String?,
    val temperature: Int,
    val condition: WeatherCondition,
    val conditionLabel: String,
    val isDay: Boolean,
    val high: Int,
    val low: Int,
    val hourly: List<HourlyDetailPoint>,
    val daily: List<DailyDetailPoint>,
    val airQuality: AirQualityReport? = null,
    val uvIndex: Double? = null,
    val surfacePressureHpa: Double? = null,
    val relativeHumidityPercent: Int? = null,
    val rainMmPerHour: Double? = null,
    val visibilityMeters: Double? = null,
    val precipitationMm: Double? = null,
    val windSpeedKmh: Double? = null,
    val windGustsKmh: Double? = null,
    val windDirectionCompass: String? = null,
    val windDirectionDegrees: Int? = null,
    val apparentTemperature: Int? = null,
    val sunriseMillis: Long? = null,
    val sunsetMillis: Long? = null,
    val cloudCoverPercent: Int? = null,
    val dewPointCelsius: Double? = null,
    val utcOffsetSeconds: Int? = null,
    val fetchedAtMillis: Long,
)
