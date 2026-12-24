package com.phamthang.launcher.data.mapper

import com.phamthang.launcher.data.remote.weather.AirQualityDto
import com.phamthang.launcher.data.remote.weather.ForecastDetailDto
import com.phamthang.launcher.data.remote.weather.HourlyDetailDto
import com.phamthang.launcher.domain.model.weather.AirQualityReport
import com.phamthang.launcher.domain.model.weather.DailyDetailPoint
import com.phamthang.launcher.domain.model.weather.HourlyDetailPoint
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherDetailReport
import kotlin.math.roundToInt
import com.phamthang.launcher.data.remote.weather.DailyDetailDto

/** Maps Open-Meteo detail and air quality DTOs to [WeatherDetailReport]. */
internal object WeatherDetailMapper {

    private const val HOURLY_LIMIT = 24
    private const val DAILY_LIMIT = 7
    private const val MILLIS_PER_SECOND = 1000L
    private const val MILLIS_PER_HOUR = 3_600_000L
    private val COMPASS_DIRECTIONS = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    /**
     * Converts [forecastDto] and optional [airQualityDto] into a [WeatherDetailReport].
     * Returns null if essential current temperature data is missing.
     */
    fun toReport(
        forecastDto: ForecastDetailDto,
        airQualityDto: AirQualityDto?,
        placeName: String?,
        nowMillis: Long,
    ): WeatherDetailReport? {
        val current = forecastDto.current ?: return null
        val temperature = current.temperature?.roundToInt() ?: return null
        val weatherCode = current.weatherCode ?: -1

        val hourlyPoints = toHourly(forecastDto.hourly, nowMillis)
        val dailyPoints = toDaily(forecastDto.daily)

        val todayDaily = dailyPoints.firstOrNull()
        val high = todayDaily?.temperatureMax ?: temperature
        val low = todayDaily?.temperatureMin ?: temperature

        val currentHourIndex = findCurrentHourIndex(forecastDto.hourly, nowMillis)
        val hourlyVisibility = currentHourIndex?.let { forecastDto.hourly?.visibility?.getOrNull(it) }
        val hourlyDewPoint = currentHourIndex?.let { forecastDto.hourly?.dewPoint?.getOrNull(it) }
        val hourlyUv = currentHourIndex?.let { forecastDto.hourly?.uvIndex?.getOrNull(it) }

        val airQuality = toAirQuality(airQualityDto)
        val resolvedUv = airQuality?.uvIndex ?: hourlyUv ?: todayDaily?.uvIndexMax

        return WeatherDetailReport(
            placeName = placeName,
            temperature = temperature,
            condition = WeatherCondition.fromWmo(weatherCode),
            conditionLabel = conditionLabel(weatherCode),
            isDay = current.isDay != 0,
            high = maxOf(high, temperature),
            low = minOf(low, temperature),
            hourly = hourlyPoints,
            daily = dailyPoints,
            airQuality = airQuality,
            uvIndex = resolvedUv,
            surfacePressureHpa = current.surfacePressure,
            relativeHumidityPercent = current.relativeHumidity,
            rainMmPerHour = current.rain,
            visibilityMeters = hourlyVisibility,
            precipitationMm = current.precipitation,
            windSpeedKmh = current.windSpeed,
            windGustsKmh = current.windGusts,
            windDirectionCompass = current.windDirection?.let(::toCompassDirection),
            windDirectionDegrees = current.windDirection,
            apparentTemperature = current.apparentTemperature?.roundToInt(),
            sunriseMillis = todayDaily?.sunriseMillis,
            sunsetMillis = todayDaily?.sunsetMillis,
            cloudCoverPercent = current.cloudCover,
            dewPointCelsius = hourlyDewPoint,
            utcOffsetSeconds = forecastDto.utcOffsetSeconds,
            fetchedAtMillis = nowMillis,
        )
    }

    fun toAirQuality(dto: AirQualityDto?): AirQualityReport? {
        val current = dto?.current ?: return null
        val hasAnyValue = listOf<Any?>(
            current.usAqi,
            current.pm25,
            current.pm10,
            current.ozone,
            current.sulphurDioxide,
            current.carbonMonoxide,
            current.nitrogenDioxide,
            current.uvIndex,
        ).any { it != null }
        if (!hasAnyValue) return null

        return AirQualityReport(
            usAqi = current.usAqi,
            pm25 = current.pm25,
            pm10 = current.pm10,
            ozone = current.ozone,
            sulphurDioxide = current.sulphurDioxide,
            carbonMonoxide = current.carbonMonoxide,
            nitrogenDioxide = current.nitrogenDioxide,
            uvIndex = current.uvIndex,
        )
    }

    fun conditionLabel(wmoCode: Int): String = when (wmoCode) {
        0 -> "Clear Sky"
        1 -> "Mainly Clear"
        2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Rain Showers"
        85, 86 -> "Snow Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Unknown"
    }

    fun toCompassDirection(degrees: Int): String {
        val normalized = ((degrees % 360) + 360) % 360
        val index = ((normalized + 22.5) / 45.0).toInt() % COMPASS_DIRECTIONS.size
        return COMPASS_DIRECTIONS[index]
    }

    private fun toHourly(hourly: HourlyDetailDto?, nowMillis: Long): List<HourlyDetailPoint> {
        if (hourly == null) return emptyList()
        val times = hourly.time.orEmpty()
        val currentHourStart = nowMillis - (nowMillis % MILLIS_PER_HOUR)
        return times.indices.mapNotNull { index ->
            val timeMillis = times[index] * MILLIS_PER_SECOND
            if (timeMillis < currentHourStart) return@mapNotNull null
            val temperature = hourly.temperature?.getOrNull(index)?.roundToInt() ?: return@mapNotNull null
            HourlyDetailPoint(
                timeMillis = timeMillis,
                temperature = temperature,
                condition = WeatherCondition.fromWmo(hourly.weatherCode?.getOrNull(index) ?: -1),
                isDay = hourly.isDay?.getOrNull(index) != 0,
                precipitationProbability = hourly.precipitationProbability?.getOrNull(index),
            )
        }.take(HOURLY_LIMIT)
    }

    private fun toDaily(daily: DailyDetailDto?): List<DailyDetailPoint> {
        if (daily == null) return emptyList()
        val times = daily.time.orEmpty()
        return times.indices.mapNotNull { index ->
            val timeMillis = times[index] * MILLIS_PER_SECOND
            val maxTemp = daily.temperatureMax?.getOrNull(index)?.roundToInt() ?: return@mapNotNull null
            val minTemp = daily.temperatureMin?.getOrNull(index)?.roundToInt() ?: return@mapNotNull null
            DailyDetailPoint(
                timeMillis = timeMillis,
                condition = WeatherCondition.fromWmo(daily.weatherCode?.getOrNull(index) ?: -1),
                temperatureMax = maxTemp,
                temperatureMin = minTemp,
                precipitationProbability = daily.precipitationProbabilityMax?.getOrNull(index),
                sunriseMillis = daily.sunrise?.getOrNull(index)?.times(MILLIS_PER_SECOND),
                sunsetMillis = daily.sunset?.getOrNull(index)?.times(MILLIS_PER_SECOND),
                uvIndexMax = daily.uvIndexMax?.getOrNull(index),
            )
        }.take(DAILY_LIMIT)
    }

    private fun findCurrentHourIndex(hourly: HourlyDetailDto?, nowMillis: Long): Int? {
        val times = hourly?.time ?: return null
        if (times.isEmpty()) return null
        val currentHourStart = nowMillis - (nowMillis % MILLIS_PER_HOUR)
        val exactOrNext = times.indexOfFirst { it * MILLIS_PER_SECOND >= currentHourStart }
        return if (exactOrNext >= 0) exactOrNext else times.lastIndex
    }
}
