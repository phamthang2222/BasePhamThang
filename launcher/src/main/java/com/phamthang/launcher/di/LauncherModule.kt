package com.phamthang.launcher.di

import android.content.Context
import androidx.room.Room
import com.phamthang.launcher.data.HomeItemDao
import com.phamthang.launcher.data.LauncherDatabase
import com.phamthang.launcher.glass.WallpaperSource
import com.phamthang.launcher.repository.AppRepository
import com.phamthang.launcher.repository.AppRepositoryImpl
import com.phamthang.launcher.repository.AppUsageRepository
import com.phamthang.launcher.repository.AppUsageRepositoryImpl
import com.phamthang.launcher.repository.HomeLayoutRepository
import com.phamthang.launcher.repository.HomeLayoutRepositoryImpl
import com.phamthang.launcher.repository.LauncherSettingsRepository
import com.phamthang.launcher.repository.LauncherSettingsRepositoryImpl
import com.phamthang.launcher.wallpaper.LauncherWallpaperRepository
import com.phamthang.launcher.wallpaper.LauncherWallpaperRepositoryImpl
import com.phamthang.launcher.wallpaper.LauncherWallpaperSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LauncherModule {

    @Binds
    @Singleton
    abstract fun bindAppRepository(impl: AppRepositoryImpl): AppRepository

    @Binds
    @Singleton
    abstract fun bindHomeLayoutRepository(impl: HomeLayoutRepositoryImpl): HomeLayoutRepository

    @Binds
    @Singleton
    abstract fun bindAppUsageRepository(impl: AppUsageRepositoryImpl): AppUsageRepository

    @Binds
    @Singleton
    abstract fun bindLauncherSettingsRepository(impl: LauncherSettingsRepositoryImpl): LauncherSettingsRepository

    @Binds
    @Singleton
    abstract fun bindLauncherWallpaperRepository(impl: LauncherWallpaperRepositoryImpl): LauncherWallpaperRepository

    /** Kính mờ lấy ảnh từ hình nền launcher tự quản lý, dự phòng bằng hình nền hệ thống. */
    @Binds
    abstract fun bindWallpaperSource(impl: LauncherWallpaperSource): WallpaperSource

    companion object {
        @Provides
        @Singleton
        fun provideLauncherDatabase(@ApplicationContext context: Context): LauncherDatabase =
            Room.databaseBuilder(context, LauncherDatabase::class.java, "launcher_database")
                .addMigrations(LauncherDatabase.MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .build()

        @Provides
        @Singleton
        fun provideHomeItemDao(database: LauncherDatabase): HomeItemDao = database.homeItemDao()
    }
}
