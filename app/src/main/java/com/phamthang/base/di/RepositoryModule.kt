package com.phamthang.base.di

import com.phamthang.base.data.local.AppPreferencesRepositoryImpl
import com.phamthang.base.data.local.LanguagePreferencesRepositoryImpl
import com.phamthang.base.data.repository.WeatherThumbnailRepositoryImpl
import com.phamthang.base.domain.repository.AppPreferencesRepository
import com.phamthang.base.domain.repository.LanguagePreferencesRepository
import com.phamthang.base.domain.repository.WeatherThumbnailRepository
import com.phamthang.base.navigation.LauncherNavigatorImpl
import com.phamthang.base.platform.locale.AppLanguageImpl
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

    @Binds
    @Singleton
    abstract fun bindAppPreferencesRepository(
        appPreferencesRepositoryImpl: AppPreferencesRepositoryImpl
    ): AppPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindLanguagePreferencesRepository(
        languagePreferencesRepositoryImpl: LanguagePreferencesRepositoryImpl
    ): LanguagePreferencesRepository
}