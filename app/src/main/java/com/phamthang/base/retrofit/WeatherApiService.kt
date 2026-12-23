package com.phamthang.base.retrofit

import com.phamthang.base.model.WeatherThumbnailDto
import retrofit2.http.GET

interface WeatherApiService {
    @GET("api/App92_IosLauncher/getWeatherThumbnail")
    suspend fun getWeatherThumbnails(): List<WeatherThumbnailDto>
}
