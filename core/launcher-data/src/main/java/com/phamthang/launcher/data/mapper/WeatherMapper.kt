package com.phamthang.launcher.data.mapper

import com.phamthang.launcher.data.remote.weather.ForecastDto
import com.phamthang.launcher.data.remote.weather.GeocodingDto
import com.phamthang.launcher.domain.model.weather.HourlyWeather
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.domain.model.weather.WeatherReport
import kotlin.math.roundToInt

/** Đổi DTO của Open-Meteo sang model của launcher (hàm thuần để unit test). */
internal object WeatherMapper {

    /** Số giờ hiện trên widget Vừa (kể cả giờ hiện tại). */
    const val HOURLY_COUNT = WeatherReport.HOURLY_COUNT

    private const val MILLIS_PER_SECOND = 1000L
    private const val MILLIS_PER_HOUR = 3_600_000L

    /** null nếu thiếu nhiệt độ hiện tại (phản hồi hỏng). */
    fun toReport(dto: ForecastDto, placeName: String?, nowMillis: Long): WeatherReport? {
        val current = dto.current ?: return null
        val temperature = current.temperature?.roundToInt() ?: return null
        val hourly = toHourly(dto, nowMillis)
        val high = dto.daily?.max?.firstOrNull()?.roundToInt()
        val low = dto.daily?.min?.firstOrNull()?.roundToInt()
        return WeatherReport(
            placeName = placeName,
            temperature = temperature,
            condition = WeatherCondition.fromWmo(current.weatherCode ?: -1),
            isDay = current.isDay != 0,
            high = maxOf(high ?: temperature, temperature),
            low = minOf(low ?: temperature, temperature),
            hourly = hourly,
            fetchedAtMillis = nowMillis,
        )
    }

    /** Vài giờ tới kể từ [nowMillis], bỏ giờ thiếu số liệu. */
    private fun toHourly(dto: ForecastDto, nowMillis: Long): List<HourlyWeather> {
        val hourly = dto.hourly ?: return emptyList()
        val times = hourly.time.orEmpty()
        val currentHourStart = nowMillis - nowMillis % MILLIS_PER_HOUR
        return times.indices.mapNotNull { index ->
            val timeMillis = times[index] * MILLIS_PER_SECOND
            val temperature = hourly.temperature?.getOrNull(index)?.roundToInt() ?: return@mapNotNull null
            if (timeMillis < currentHourStart) return@mapNotNull null
            HourlyWeather(
                timeMillis = timeMillis,
                temperature = temperature,
                condition = WeatherCondition.fromWmo(hourly.weatherCode?.getOrNull(index) ?: -1),
                isDay = hourly.isDay?.getOrNull(index) != 0,
            )
        }.take(HOURLY_COUNT)
    }

    /** Kết quả tìm thành phố, bỏ mục thiếu tên hoặc toạ độ. */
    fun toPlaces(dto: GeocodingDto): List<WeatherPlace> = dto.results.orEmpty().mapNotNull { place ->
        val name = place.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val latitude = place.latitude ?: return@mapNotNull null
        val longitude = place.longitude ?: return@mapNotNull null
        val region = listOfNotNull(place.admin1, place.country)
            .filter { it.isNotBlank() && it != name }
            .distinct()
            .joinToString(", ")
            .ifEmpty { null }
        WeatherPlace(name, latitude, longitude, region)
    }
}
