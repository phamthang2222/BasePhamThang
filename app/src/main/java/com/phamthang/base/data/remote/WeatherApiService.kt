package com.phamthang.base.data.remote

import retrofit2.http.GET

interface WeatherApiService {
    @GET("api/App92_IosLauncher/getWeatherThumbnail")
    suspend fun getWeatherThumbnails(): List<WeatherThumbnailDto>
}
