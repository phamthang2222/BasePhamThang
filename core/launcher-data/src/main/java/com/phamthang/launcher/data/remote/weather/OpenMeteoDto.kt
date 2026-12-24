package com.phamthang.launcher.data.remote.weather

import com.google.gson.annotations.SerializedName

/** DTO của Open-Meteo; chỉ dùng trong tầng data, đổi sang model bằng WeatherMapper. */
internal data class ForecastDto(
    @SerializedName("current") val current: CurrentDto? = null,
    @SerializedName("hourly") val hourly: HourlyDto? = null,
    @SerializedName("daily") val daily: DailyDto? = null,
)

/** Thời tiết hiện tại. */
internal data class CurrentDto(
    @SerializedName("time") val time: Long? = null,
    @SerializedName("temperature_2m") val temperature: Double? = null,
    @SerializedName("weather_code") val weatherCode: Int? = null,
    @SerializedName("is_day") val isDay: Int? = null,
)

/** Dự báo theo giờ: các danh sách song song, cùng vị trí là cùng một giờ. */
internal data class HourlyDto(
    @SerializedName("time") val time: List<Long>? = null,
    @SerializedName("temperature_2m") val temperature: List<Double?>? = null,
    @SerializedName("weather_code") val weatherCode: List<Int?>? = null,
    @SerializedName("is_day") val isDay: List<Int?>? = null,
)

/** Nhiệt độ cao nhất và thấp nhất theo ngày. */
internal data class DailyDto(
    @SerializedName("time") val time: List<Long>? = null,
    @SerializedName("temperature_2m_max") val max: List<Double?>? = null,
    @SerializedName("temperature_2m_min") val min: List<Double?>? = null,
)

/** Kết quả tìm thành phố. */
internal data class GeocodingDto(
    @SerializedName("results") val results: List<GeocodingPlaceDto>? = null,
)

/** Một thành phố trong kết quả tìm. */
internal data class GeocodingPlaceDto(
    @SerializedName("name") val name: String? = null,
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("admin1") val admin1: String? = null,
    @SerializedName("country") val country: String? = null,
)
