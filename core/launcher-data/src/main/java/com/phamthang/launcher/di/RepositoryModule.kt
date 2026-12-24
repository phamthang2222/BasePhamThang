package com.phamthang.launcher.di

import com.phamthang.launcher.domain.repository.BadgeNotificationRepository
import com.phamthang.launcher.data.repository.BadgeNotificationRepositoryImpl
import com.phamthang.launcher.common.Clock
import com.phamthang.launcher.common.IdGenerator
import com.phamthang.launcher.common.SystemClock
import com.phamthang.launcher.common.UuidIdGenerator
import com.phamthang.launcher.domain.repository.WallpaperSource
import com.phamthang.launcher.domain.repository.AppLibraryRepository
import com.phamthang.launcher.data.repository.AppLibraryRepositoryImpl
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.data.repository.AppRepositoryImpl
import com.phamthang.launcher.domain.repository.AppUsageRepository
import com.phamthang.launcher.data.repository.AppUsageRepositoryImpl
import com.phamthang.launcher.domain.repository.CalendarRepository
import com.phamthang.launcher.data.repository.CalendarRepositoryImpl
import com.phamthang.launcher.domain.repository.CustomAppIconRepository
import com.phamthang.launcher.data.repository.CustomAppIconRepositoryImpl
import com.phamthang.launcher.domain.repository.CustomAppNameRepository
import com.phamthang.launcher.data.repository.CustomAppNameRepositoryImpl
import com.phamthang.launcher.domain.repository.DeviceLocationProvider
import com.phamthang.launcher.data.repository.DeviceLocationProviderImpl
import com.phamthang.launcher.domain.repository.HiddenAppsRepository
import com.phamthang.launcher.data.repository.HiddenAppsRepositoryImpl
import com.phamthang.launcher.domain.repository.HomeLayoutRepository
import com.phamthang.launcher.data.repository.HomeLayoutRepositoryImpl
import com.phamthang.launcher.domain.repository.LauncherSettingsRepository
import com.phamthang.launcher.data.repository.LauncherSettingsRepositoryImpl
import com.phamthang.launcher.domain.repository.WeatherDetailRepository
import com.phamthang.launcher.data.repository.WeatherDetailRepositoryImpl
import com.phamthang.launcher.domain.repository.WeatherRepository
import com.phamthang.launcher.data.repository.WeatherRepositoryImpl
import com.phamthang.launcher.domain.repository.WidgetPrefsRepository
import com.phamthang.launcher.data.repository.WidgetPrefsRepositoryImpl
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.data.repository.LauncherThemeRepositoryImpl
import com.phamthang.launcher.domain.repository.ThemeCatalogRepository
import com.phamthang.launcher.data.repository.ThemeCatalogRepositoryImpl
import com.phamthang.launcher.domain.repository.ThemeApplyRepository
import com.phamthang.launcher.data.repository.ThemeApplyRepositoryImpl
import com.phamthang.launcher.domain.repository.ThemeAssetRepository
import com.phamthang.launcher.data.repository.ThemeAssetRepositoryImpl
import com.phamthang.launcher.domain.repository.ServerThemeRepository
import com.phamthang.launcher.data.repository.ServerThemeRepositoryImpl
import com.phamthang.launcher.domain.repository.LauncherWallpaperRepository
import com.phamthang.launcher.data.repository.LauncherWallpaperRepositoryImpl
import com.phamthang.launcher.domain.repository.WallpaperInfoProvider
import com.phamthang.launcher.platform.wallpaper.LauncherWallpaperSource
import com.phamthang.launcher.platform.wallpaper.SystemWallpaperInfo
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindIdGenerator(impl: UuidIdGenerator): IdGenerator

    @Binds
    @Singleton
    abstract fun bindClock(impl: SystemClock): Clock

    @Binds
    @Singleton
    internal abstract fun bindAppRepository(impl: AppRepositoryImpl): AppRepository

    @Binds
    @Singleton
    internal abstract fun bindCustomAppNameRepository(impl: CustomAppNameRepositoryImpl): CustomAppNameRepository

    /** Icon người dùng tự chọn cho từng app. */
    @Binds
    @Singleton
    internal abstract fun bindCustomAppIconRepository(impl: CustomAppIconRepositoryImpl): CustomAppIconRepository

    @Binds
    @Singleton
    internal abstract fun bindHomeLayoutRepository(impl: HomeLayoutRepositoryImpl): HomeLayoutRepository

    @Binds
    @Singleton
    internal abstract fun bindHiddenAppsRepository(impl: HiddenAppsRepositoryImpl): HiddenAppsRepository

    @Binds
    @Singleton
    internal abstract fun bindAppUsageRepository(impl: AppUsageRepositoryImpl): AppUsageRepository

    @Binds
    @Singleton
    internal abstract fun bindLauncherSettingsRepository(impl: LauncherSettingsRepositoryImpl): LauncherSettingsRepository

    @Binds
    @Singleton
    internal abstract fun bindWeatherRepository(impl: WeatherRepositoryImpl): WeatherRepository

    @Binds
    @Singleton
    internal abstract fun bindWeatherDetailRepository(impl: WeatherDetailRepositoryImpl): WeatherDetailRepository

    @Binds
    @Singleton
    internal abstract fun bindCalendarRepository(impl: CalendarRepositoryImpl): CalendarRepository

    @Binds
    internal abstract fun bindDeviceLocationProvider(impl: DeviceLocationProviderImpl): DeviceLocationProvider

    @Binds
    @Singleton
    internal abstract fun bindLauncherWallpaperRepository(impl: LauncherWallpaperRepositoryImpl): LauncherWallpaperRepository

    /** Danh mục cho màn Theme: theme từ server cộng theme có sẵn trong app. */
    @Binds
    @Singleton
    internal abstract fun bindThemeCatalogRepository(impl: ThemeCatalogRepositoryImpl): ThemeCatalogRepository

    /** Phần danh mục lấy từ server, có bản lưu trên máy khi mất mạng. */
    @Binds
    @Singleton
    internal abstract fun bindServerThemeRepository(impl: ServerThemeRepositoryImpl): ServerThemeRepository

    @Binds
    @Singleton
    internal abstract fun bindLauncherThemeRepository(impl: LauncherThemeRepositoryImpl): LauncherThemeRepository

    /** Tải ảnh của theme rồi áp dụng lên Home. */
    @Binds
    @Singleton
    internal abstract fun bindThemeApplyRepository(impl: ThemeApplyRepositoryImpl): ThemeApplyRepository

    @Binds
    @Singleton
    internal abstract fun bindThemeAssetRepository(impl: ThemeAssetRepositoryImpl): ThemeAssetRepository

    @Binds
    @Singleton
    internal abstract fun bindAppLibraryRepository(impl: AppLibraryRepositoryImpl): AppLibraryRepository

    @Binds
    @Singleton
    internal abstract fun bindBadgeNotificationRepository(impl: BadgeNotificationRepositoryImpl): BadgeNotificationRepository

    @Binds
    @Singleton
    internal abstract fun bindWidgetPrefsRepository(impl: WidgetPrefsRepositoryImpl): WidgetPrefsRepository

    /** Kính mờ lấy ảnh từ hình nền launcher tự quản lý, dự phòng bằng hình nền hệ thống. */
    @Binds
    internal abstract fun bindWallpaperSource(impl: LauncherWallpaperSource): WallpaperSource

    @Binds
    internal abstract fun bindWallpaperInfoProvider(impl: SystemWallpaperInfo): WallpaperInfoProvider
}
