package com.phamthang.launcher.data.weather

import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

/**
 * Open-Meteo: dự báo thời tiết miễn phí, không cần API key (gói miễn phí chỉ cho dùng phi thương mại;
 * nếu app có quảng cáo hoặc thu tiền cần mua gói thương mại và thêm tham số apikey).
 * Thời gian trả về dạng unix giây (timeformat=unixtime), nhiệt độ độ C.
 */
interface OpenMeteoApi {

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

    companion object {
        const val BASE_URL = "https://api.open-meteo.com/"
        const val GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"
    }
}
