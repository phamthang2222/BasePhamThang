package com.phamthang.launcher.data.remote.weather

import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

/**
 * Open-Meteo: dự báo thời tiết miễn phí, không cần API key (gói miễn phí chỉ cho dùng phi thương mại;
 * nếu app có quảng cáo hoặc thu tiền cần mua gói thương mại và thêm tham số apikey).
 * Thời gian trả về dạng unix giây (timeformat=unixtime), nhiệt độ độ C.
 */
internal interface OpenMeteoApi {

    /** Thời tiết hiện tại, vài giờ tới và nhiệt độ cao/thấp của hôm nay tại một toạ độ. */
    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,weather_code,is_day",
        @Query("hourly") hourly: String = "temperature_2m,weather_code,is_day",
        @Query("daily") daily: String = "temperature_2m_max,temperature_2m_min",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 2,
        @Query("forecast_hours") forecastHours: Int = 7,
        @Query("timeformat") timeFormat: String = "unixtime",
    ): ForecastDto

    /** Tìm thành phố theo tên (dịch vụ geocoding nằm ở host khác nên truyền URL đầy đủ). */
    @GET
    suspend fun searchPlaces(
        @Url url: String = GEOCODING_URL,
        @Query("name") name: String,
        @Query("count") count: Int = 8,
        @Query("language") language: String,
        @Query("format") format: String = "json",
    ): GeocodingDto

    /** Detailed weather forecast (current metrics, hourly, and 7-day daily) for a coordinate. */
    @GET("v1/forecast")
    suspend fun forecastDetail(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,rain,weather_code,cloud_cover,surface_pressure,wind_speed_10m,wind_direction_10m,wind_gusts_10m",
        @Query("hourly") hourly: String = "temperature_2m,weather_code,is_day,precipitation_probability,visibility,dew_point_2m,uv_index",
        @Query("daily") daily: String = "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 7,
        @Query("timeformat") timeFormat: String = "unixtime",
    ): ForecastDetailDto

    /** Current air quality metrics from the Open-Meteo Air Quality host. */
    @GET
    suspend fun airQuality(
        @Url url: String = AIR_QUALITY_URL,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "us_aqi,pm2_5,pm10,ozone,sulphur_dioxide,carbon_monoxide,nitrogen_dioxide,uv_index",
        @Query("timezone") timezone: String = "auto",
        @Query("timeformat") timeFormat: String = "unixtime",
    ): AirQualityDto

    companion object {
        const val BASE_URL = "https://api.open-meteo.com/"
        const val GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"
        const val AIR_QUALITY_URL = "https://air-quality-api.open-meteo.com/v1/air-quality"
    }
}
