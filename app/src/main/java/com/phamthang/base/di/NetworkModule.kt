package com.phamthang.base.di

import com.google.gson.Gson
import com.phamthang.base.data.remote.WeatherApiService
import com.phamthang.launcher.common.LauncherGson
import com.phamthang.launcher.common.LauncherHttpClient
import com.phamthang.launcher.common.LauncherThemeBaseUrl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    private const val TIMEOUT_SECONDS = 20L

    @Provides
    @Singleton
    fun provideWeatherApiService(
        @LauncherHttpClient client: OkHttpClient,
        @LauncherGson gson: Gson,
        @LauncherThemeBaseUrl baseUrl: String,
    ): WeatherApiService {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client.newBuilder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build())
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(WeatherApiService::class.java)
    }
}