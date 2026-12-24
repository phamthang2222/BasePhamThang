package com.phamthang.launcher.data.local.prefs

import com.google.gson.annotations.SerializedName
import com.phamthang.launcher.domain.model.weather.AirQualityReport
import com.phamthang.launcher.domain.model.weather.DailyDetailPoint
import com.phamthang.launcher.domain.model.weather.HourlyDetailPoint
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherDetailReport

/** SharedPreferences DTO for [HourlyDetailPoint]; field names preserve legacy JSON compatibility. */
internal data class HourlyDetailCacheDto(
    @SerializedName("timeMillis") val timeMillis: Long? = null,
    @SerializedName("temperature") val temperature: Int? = null,
    @SerializedName("condition") val condition: String? = null,
    @SerializedName("isDay") val isDay: Boolean? = null,
    @SerializedName("precipitationProbability") val precipitationProbability: Int? = null,
) {
    fun toDomain(): HourlyDetailPoint? {
        val time = timeMillis ?: return null
        val temp = temperature ?: return null
        val cond = condition?.let { value ->
            WeatherCondition.entries.firstOrNull { it.name == value }
        } ?: return null
        val day = isDay ?: return null
        return HourlyDetailPoint(
            timeMillis = time,
            temperature = temp,
            condition = cond,
            isDay = day,
            precipitationProbability = precipitationProbability,
        )
    }
}

/** SharedPreferences DTO for [DailyDetailPoint]; field names preserve legacy JSON compatibility. */
internal data class DailyDetailCacheDto(
    @SerializedName("timeMillis") val timeMillis: Long? = null,
    @SerializedName("condition") val condition: String? = null,
    @SerializedName("temperatureMax") val temperatureMax: Int? = null,
    @SerializedName("temperatureMin") val temperatureMin: Int? = null,
    @SerializedName("precipitationProbability") val precipitationProbability: Int? = null,
    @SerializedName("sunriseMillis") val sunriseMillis: Long? = null,
    @SerializedName("sunsetMillis") val sunsetMillis: Long? = null,
    @SerializedName("uvIndexMax") val uvIndexMax: Double? = null,
) {
    fun toDomain(): DailyDetailPoint? {
        val time = timeMillis ?: return null
        val cond = condition?.let { value ->
            WeatherCondition.entries.firstOrNull { it.name == value }
        } ?: return null
        val max = temperatureMax ?: return null
        val min = temperatureMin ?: return null
        return DailyDetailPoint(
            timeMillis = time,
            condition = cond,
            temperatureMax = max,
            temperatureMin = min,
            precipitationProbability = precipitationProbability,
            sunriseMillis = sunriseMillis,
            sunsetMillis = sunsetMillis,
            uvIndexMax = uvIndexMax,
        )
    }
}

/** SharedPreferences DTO for [AirQualityReport]; field names preserve legacy JSON compatibility. */
internal data class AirQualityCacheDto(
    @SerializedName("usAqi") val usAqi: Int? = null,
    @SerializedName("pm25") val pm25: Double? = null,
    @SerializedName("pm10") val pm10: Double? = null,
    @SerializedName("ozone") val ozone: Double? = null,
    @SerializedName("sulphurDioxide") val sulphurDioxide: Double? = null,
    @SerializedName("carbonMonoxide") val carbonMonoxide: Double? = null,
    @SerializedName("nitrogenDioxide") val nitrogenDioxide: Double? = null,
    @SerializedName("uvIndex") val uvIndex: Double? = null,
) {
    fun toDomain(): AirQualityReport = AirQualityReport(
        usAqi = usAqi,
        pm25 = pm25,
        pm10 = pm10,
        ozone = ozone,
        sulphurDioxide = sulphurDioxide,
        carbonMonoxide = carbonMonoxide,
        nitrogenDioxide = nitrogenDioxide,
        uvIndex = uvIndex,
    )
}

/** SharedPreferences DTO for [WeatherDetailReport]; returns null on incomplete/corrupt cache entries. */
internal data class WeatherDetailCacheDto(
    @SerializedName("placeName") val placeName: String? = null,
    @SerializedName("temperature") val temperature: Int? = null,
    @SerializedName("condition") val condition: String? = null,
    @SerializedName("conditionLabel") val conditionLabel: String? = null,
    @SerializedName("isDay") val isDay: Boolean? = null,
    @SerializedName("high") val high: Int? = null,
    @SerializedName("low") val low: Int? = null,
    @SerializedName("hourly") val hourly: List<HourlyDetailCacheDto?>? = null,
    @SerializedName("daily") val daily: List<DailyDetailCacheDto?>? = null,
    @SerializedName("airQuality") val airQuality: AirQualityCacheDto? = null,
    @SerializedName("uvIndex") val uvIndex: Double? = null,
    @SerializedName("surfacePressureHpa") val surfacePressureHpa: Double? = null,
    @SerializedName("relativeHumidityPercent") val relativeHumidityPercent: Int? = null,
    @SerializedName("rainMmPerHour") val rainMmPerHour: Double? = null,
    @SerializedName("visibilityMeters") val visibilityMeters: Double? = null,
    @SerializedName("precipitationMm") val precipitationMm: Double? = null,
    @SerializedName("windSpeedKmh") val windSpeedKmh: Double? = null,
    @SerializedName("windGustsKmh") val windGustsKmh: Double? = null,
    @SerializedName("windDirectionCompass") val windDirectionCompass: String? = null,
    @SerializedName("windDirectionDegrees") val windDirectionDegrees: Int? = null,
    @SerializedName("apparentTemperature") val apparentTemperature: Int? = null,
    @SerializedName("sunriseMillis") val sunriseMillis: Long? = null,
    @SerializedName("sunsetMillis") val sunsetMillis: Long? = null,
    @SerializedName("cloudCoverPercent") val cloudCoverPercent: Int? = null,
    @SerializedName("dewPointCelsius") val dewPointCelsius: Double? = null,
    @SerializedName("utcOffsetSeconds") val utcOffsetSeconds: Int? = null,
    @SerializedName("fetchedAtMillis") val fetchedAtMillis: Long? = null,
) {
    fun toDomain(): WeatherDetailReport? {
        val temp = temperature ?: return null
        val cond = condition?.let { value ->
            WeatherCondition.entries.firstOrNull { it.name == value }
        } ?: return null
        val label = conditionLabel ?: return null
        val day = isDay ?: return null
        val highTemp = high ?: return null
        val lowTemp = low ?: return null
        val hourlyPoints = hourly?.mapNotNull { it?.toDomain() } ?: return null
        val dailyPoints = daily?.mapNotNull { it?.toDomain() } ?: return null
        val fetchedAt = fetchedAtMillis ?: return null
        return WeatherDetailReport(
            placeName = placeName,
            temperature = temp,
            condition = cond,
            conditionLabel = label,
            isDay = day,
            high = highTemp,
            low = lowTemp,
            hourly = hourlyPoints,
            daily = dailyPoints,
            airQuality = airQuality?.toDomain(),
            uvIndex = uvIndex,
            surfacePressureHpa = surfacePressureHpa,
            relativeHumidityPercent = relativeHumidityPercent,
            rainMmPerHour = rainMmPerHour,
            visibilityMeters = visibilityMeters,
            precipitationMm = precipitationMm,
            windSpeedKmh = windSpeedKmh,
            windGustsKmh = windGustsKmh,
            windDirectionCompass = windDirectionCompass,
            windDirectionDegrees = windDirectionDegrees,
            apparentTemperature = apparentTemperature,
            sunriseMillis = sunriseMillis,
            sunsetMillis = sunsetMillis,
            cloudCoverPercent = cloudCoverPercent,
            dewPointCelsius = dewPointCelsius,
            utcOffsetSeconds = utcOffsetSeconds,
            fetchedAtMillis = fetchedAt,
        )
    }
}

internal fun HourlyDetailPoint.toDto(): HourlyDetailCacheDto = HourlyDetailCacheDto(
    timeMillis = timeMillis,
    temperature = temperature,
    condition = condition.name,
    isDay = isDay,
    precipitationProbability = precipitationProbability,
)

internal fun DailyDetailPoint.toDto(): DailyDetailCacheDto = DailyDetailCacheDto(
    timeMillis = timeMillis,
    condition = condition.name,
    temperatureMax = temperatureMax,
    temperatureMin = temperatureMin,
    precipitationProbability = precipitationProbability,
    sunriseMillis = sunriseMillis,
    sunsetMillis = sunsetMillis,
    uvIndexMax = uvIndexMax,
)

internal fun AirQualityReport.toDto(): AirQualityCacheDto = AirQualityCacheDto(
    usAqi = usAqi,
    pm25 = pm25,
    pm10 = pm10,
    ozone = ozone,
    sulphurDioxide = sulphurDioxide,
    carbonMonoxide = carbonMonoxide,
    nitrogenDioxide = nitrogenDioxide,
    uvIndex = uvIndex,
)

internal fun WeatherDetailReport.toDto(): WeatherDetailCacheDto = WeatherDetailCacheDto(
    placeName = placeName,
    temperature = temperature,
    condition = condition.name,
    conditionLabel = conditionLabel,
    isDay = isDay,
    high = high,
    low = low,
    hourly = hourly.map { it.toDto() },
    daily = daily.map { it.toDto() },
    airQuality = airQuality?.toDto(),
    uvIndex = uvIndex,
    surfacePressureHpa = surfacePressureHpa,
    relativeHumidityPercent = relativeHumidityPercent,
    rainMmPerHour = rainMmPerHour,
    visibilityMeters = visibilityMeters,
    precipitationMm = precipitationMm,
    windSpeedKmh = windSpeedKmh,
    windGustsKmh = windGustsKmh,
    windDirectionCompass = windDirectionCompass,
    windDirectionDegrees = windDirectionDegrees,
    apparentTemperature = apparentTemperature,
    sunriseMillis = sunriseMillis,
    sunsetMillis = sunsetMillis,
    cloudCoverPercent = cloudCoverPercent,
    dewPointCelsius = dewPointCelsius,
    utcOffsetSeconds = utcOffsetSeconds,
    fetchedAtMillis = fetchedAtMillis,
)
