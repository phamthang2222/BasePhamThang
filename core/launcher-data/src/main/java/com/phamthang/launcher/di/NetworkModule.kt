package com.phamthang.launcher.di

import com.google.gson.Gson
import com.phamthang.launcher.coredata.BuildConfig
import com.phamthang.launcher.common.LauncherGson
import com.phamthang.launcher.common.LauncherHttpClient
import com.phamthang.launcher.common.LauncherThemeBaseUrl
import com.phamthang.launcher.data.remote.theme.ThemeApi
import com.phamthang.launcher.data.remote.weather.OpenMeteoApi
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

    @Provides
    @Singleton
    @LauncherGson
    fun provideGson(): Gson = Gson()

    @Provides
    @Singleton
    @LauncherHttpClient
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .build()

    @Provides
    @LauncherThemeBaseUrl
    fun provideThemeBaseUrl(): String = BuildConfig.LAUNCHER_THEME_BASE_URL

    /**
     * Retrofit riêng của launcher, chỉ cung cấp [OpenMeteoApi] (không cung cấp Retrofit/OkHttp không qualifier)
     * để không trùng binding với module mạng của app.
     */
    @Provides
    @Singleton
    @JvmName("provideOpenMeteoApi")
    internal fun provideOpenMeteoApi(
        @LauncherHttpClient client: OkHttpClient,
        @LauncherGson gson: Gson,
    ): OpenMeteoApi =
        Retrofit.Builder()
            .baseUrl(OpenMeteoApi.BASE_URL)
            .client(client.newBuilder().callTimeout(20, TimeUnit.SECONDS).build())
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(OpenMeteoApi::class.java)

    /** API theme của app, chia sẻ chung OkHttpClient và Gson có qualifier với [provideOpenMeteoApi]. */
    @Provides
    @Singleton
    @JvmName("provideThemeApi")
    internal fun provideThemeApi(
        @LauncherHttpClient client: OkHttpClient,
        @LauncherGson gson: Gson,
        @LauncherThemeBaseUrl baseUrl: String,
    ): ThemeApi =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ThemeApi::class.java)
}
