package com.phamthang.base.di

import com.phamthang.base.locale.AppLanguageImpl
import com.phamthang.base.navigation.LauncherNavigatorImpl
import com.phamthang.base.repository.WallpaperRepository
import com.phamthang.base.repository.WallpaperRepositoryImpl
import com.phamthang.base.repository.WeatherThumbnailRepository
import com.phamthang.base.repository.WeatherThumbnailRepositoryImpl
import com.phamthang.launcher.domain.repository.AppLanguage
import com.phamthang.launcher.presentation.navigation.LauncherNavigator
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
    abstract fun bindWallpaperRepository(
        wallpaperRepositoryImpl: WallpaperRepositoryImpl
    ): WallpaperRepository

    @Binds
    @Singleton
    abstract fun bindLauncherNavigator(
        launcherNavigatorImpl: LauncherNavigatorImpl
    ): LauncherNavigator

    @Binds
    @Singleton
    abstract fun bindAppLanguage(
        appLanguageImpl: AppLanguageImpl
    ): AppLanguage

    @Binds
    @Singleton
    abstract fun bindWeatherThumbnailRepository(
        weatherThumbnailRepositoryImpl: WeatherThumbnailRepositoryImpl
    ): WeatherThumbnailRepository

}