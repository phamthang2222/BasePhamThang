package com.phamthang.base.di

import com.phamthang.base.repository.DressUpRepository
import com.phamthang.base.repository.DressUpRepositoryImpl
import com.phamthang.base.repository.WallpaperRepository
import com.phamthang.base.repository.WallpaperRepositoryImpl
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
    abstract fun bindDressUpRepository(
        dressUpRepositoryImpl: DressUpRepositoryImpl
    ): DressUpRepository

}
