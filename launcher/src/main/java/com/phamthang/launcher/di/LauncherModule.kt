package com.phamthang.launcher.di

import android.content.Context
import androidx.room.Room
import com.phamthang.launcher.badge.BadgeNotificationRepository
import com.phamthang.launcher.badge.BadgeNotificationRepositoryImpl
import com.phamthang.launcher.data.HiddenAppDao
import com.phamthang.launcher.data.HomeItemDao
import com.phamthang.launcher.data.LauncherDatabase
import com.phamthang.launcher.data.theme.ThemeApi
import com.phamthang.launcher.data.theme.ThemeJsonCache
import com.phamthang.launcher.data.weather.OpenMeteoApi
import com.phamthang.launcher.glass.WallpaperSource
import com.phamthang.launcher.library.AppLibraryRepository
import com.phamthang.launcher.library.AppLibraryRepositoryImpl
import com.phamthang.launcher.repository.AppRepository
import com.phamthang.launcher.repository.AppRepositoryImpl
import com.phamthang.launcher.repository.AppUsageRepository
import com.phamthang.launcher.repository.AppUsageRepositoryImpl
import com.phamthang.launcher.repository.CalendarRepository
import com.phamthang.launcher.repository.CalendarRepositoryImpl
import com.phamthang.launcher.repository.CustomAppIconRepository
import com.phamthang.launcher.repository.CustomAppIconRepositoryImpl
import com.phamthang.launcher.repository.CustomAppNameRepository
import com.phamthang.launcher.repository.CustomAppNameRepositoryImpl
import com.phamthang.launcher.repository.DeviceLocationProvider
import com.phamthang.launcher.repository.DeviceLocationProviderImpl
import com.phamthang.launcher.repository.HiddenAppsRepository
import com.phamthang.launcher.repository.HiddenAppsRepositoryImpl
import com.phamthang.launcher.repository.HomeLayoutRepository
import com.phamthang.launcher.repository.HomeLayoutRepositoryImpl
import com.phamthang.launcher.repository.LauncherSettingsRepository
import com.phamthang.launcher.repository.LauncherSettingsRepositoryImpl
import com.phamthang.launcher.repository.WeatherDetailRepository
import com.phamthang.launcher.repository.WeatherDetailRepositoryImpl
import com.phamthang.launcher.repository.WeatherRepository
import com.phamthang.launcher.repository.WeatherRepositoryImpl
import com.phamthang.launcher.theme.LauncherThemeRepository
import com.phamthang.launcher.theme.LauncherThemeRepositoryImpl
import com.phamthang.launcher.theme.ThemeCatalogRepository
import com.phamthang.launcher.theme.ThemeCatalogRepositoryImpl
import com.phamthang.launcher.theme.apply.ThemeApplyRepository
import com.phamthang.launcher.theme.apply.ThemeApplyRepositoryImpl
import com.phamthang.launcher.theme.apply.ThemeFileStore
import com.phamthang.launcher.theme.server.ServerThemeRepository
import com.phamthang.launcher.theme.server.ServerThemeRepositoryImpl
import com.phamthang.launcher.wallpaper.LauncherWallpaperRepository
import com.phamthang.launcher.wallpaper.LauncherWallpaperRepositoryImpl
import com.phamthang.launcher.wallpaper.LauncherWallpaperSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LauncherModule {

    @Binds
    @Singleton
    abstract fun bindAppRepository(impl: AppRepositoryImpl): AppRepository

    @Binds
    @Singleton
    abstract fun bindCustomAppNameRepository(impl: CustomAppNameRepositoryImpl): CustomAppNameRepository

    /** Icon người dùng tự chọn cho từng app. */
    @Binds
    @Singleton
    abstract fun bindCustomAppIconRepository(impl: CustomAppIconRepositoryImpl): CustomAppIconRepository

    @Binds
    @Singleton
    abstract fun bindHomeLayoutRepository(impl: HomeLayoutRepositoryImpl): HomeLayoutRepository

    @Binds
    @Singleton
    abstract fun bindHiddenAppsRepository(impl: HiddenAppsRepositoryImpl): HiddenAppsRepository

    @Binds
    @Singleton
    abstract fun bindAppUsageRepository(impl: AppUsageRepositoryImpl): AppUsageRepository

    @Binds
    @Singleton
    abstract fun bindLauncherSettingsRepository(impl: LauncherSettingsRepositoryImpl): LauncherSettingsRepository

    @Binds
    @Singleton
    abstract fun bindWeatherRepository(impl: WeatherRepositoryImpl): WeatherRepository

    @Binds
    @Singleton
    abstract fun bindWeatherDetailRepository(impl: WeatherDetailRepositoryImpl): WeatherDetailRepository

    @Binds
    @Singleton
    abstract fun bindCalendarRepository(impl: CalendarRepositoryImpl): CalendarRepository

    @Binds
    abstract fun bindDeviceLocationProvider(impl: DeviceLocationProviderImpl): DeviceLocationProvider

    @Binds
    @Singleton
    abstract fun bindLauncherWallpaperRepository(impl: LauncherWallpaperRepositoryImpl): LauncherWallpaperRepository

    /** Danh mục cho màn Theme: theme từ server cộng theme có sẵn trong app. */
    @Binds
    @Singleton
    abstract fun bindThemeCatalogRepository(impl: ThemeCatalogRepositoryImpl): ThemeCatalogRepository

    /** Phần danh mục lấy từ server, có bản lưu trên máy khi mất mạng. */
    @Binds
    @Singleton
    abstract fun bindServerThemeRepository(impl: ServerThemeRepositoryImpl): ServerThemeRepository

    @Binds
    @Singleton
    abstract fun bindLauncherThemeRepository(impl: LauncherThemeRepositoryImpl): LauncherThemeRepository

    /** Tải ảnh của theme rồi áp dụng lên Home. */
    @Binds
    @Singleton
    abstract fun bindThemeApplyRepository(impl: ThemeApplyRepositoryImpl): ThemeApplyRepository

    @Binds
    @Singleton
    abstract fun bindAppLibraryRepository(impl: AppLibraryRepositoryImpl): AppLibraryRepository

    @Binds
    @Singleton
    abstract fun bindBadgeNotificationRepository(impl: BadgeNotificationRepositoryImpl): BadgeNotificationRepository

    /** Kính mờ lấy ảnh từ hình nền launcher tự quản lý, dự phòng bằng hình nền hệ thống. */
    @Binds
    abstract fun bindWallpaperSource(impl: LauncherWallpaperSource): WallpaperSource

    companion object {
        @Provides
        @Singleton
        fun provideLauncherDatabase(@ApplicationContext context: Context): LauncherDatabase =
            Room.databaseBuilder(context, LauncherDatabase::class.java, "launcher_database")
                .addMigrations(LauncherDatabase.MIGRATION_1_2, LauncherDatabase.MIGRATION_2_3)
                .fallbackToDestructiveMigration()
                .build()

        /**
         * Retrofit riêng của launcher, chỉ cung cấp [OpenMeteoApi] (không cung cấp Retrofit/OkHttp)
         * để không trùng binding với module mạng của app.
         */
        @Provides
        @Singleton
        fun provideOpenMeteoApi(): OpenMeteoApi =
            Retrofit.Builder()
                .baseUrl(OpenMeteoApi.BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(OpenMeteoApi::class.java)

        /** API theme của app, cũng dùng Retrofit riêng như [provideOpenMeteoApi]. */
        @Provides
        @Singleton
        fun provideThemeApi(): ThemeApi =
            Retrofit.Builder()
                .baseUrl(ThemeApi.BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ThemeApi::class.java)

        /** Bản JSON theme gần nhất, lưu trong bộ nhớ riêng của app. */
        @Provides
        @Singleton
        fun provideThemeJsonCache(@ApplicationContext context: Context): ThemeJsonCache =
            ThemeJsonCache(File(context.filesDir, "theme/catalog.json"))

        /** Ảnh theme đã tải, trong bộ nhớ riêng của app. */
        @Provides
        @Singleton
        fun provideThemeFileStore(@ApplicationContext context: Context): ThemeFileStore =
            ThemeFileStore(File(context.filesDir, "theme/downloads"))

        @Provides
        @Singleton
        fun provideHomeItemDao(database: LauncherDatabase): HomeItemDao = database.homeItemDao()

        @Provides
        @Singleton
        fun provideHiddenAppDao(database: LauncherDatabase): HiddenAppDao = database.hiddenAppDao()
    }
}
