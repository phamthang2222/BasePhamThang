package com.phamthang.base.core.di

import com.phamthang.base.data.local.AppPreferencesImpl
import com.phamthang.base.data.wallpaper.WallpaperRepositoryImpl
import com.phamthang.base.domain.preferences.AppPreferences
import com.phamthang.base.domain.wallpaper.WallpaperRepository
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
    abstract fun bindAppPreferences(
        appPreferencesImpl: AppPreferencesImpl
    ): AppPreferences

    @Binds
    @Singleton
    abstract fun bindWallpaperRepository(
        wallpaperRepositoryImpl: WallpaperRepositoryImpl
    ): WallpaperRepository
}
