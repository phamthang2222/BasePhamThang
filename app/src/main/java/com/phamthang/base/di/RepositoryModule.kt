package com.phamthang.base.di

import com.phamthang.base.data.effect.EffectRepositoryImpl
import com.phamthang.base.data.hand.HandDetector
import com.phamthang.base.data.hand.MediaPipeHandDetector
import com.phamthang.base.data.video.VideoStore
import com.phamthang.base.data.video.VideoStoreImpl
import com.phamthang.base.domain.effect.EffectRepository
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
    abstract fun bindVideoStore(videoStoreImpl: VideoStoreImpl): VideoStore

    @Binds
    @Singleton
    abstract fun bindEffectRepository(
        effectRepositoryImpl: EffectRepositoryImpl
    ): EffectRepository

    // Not a singleton: every camera screen loads and closes its own model.
    @Binds
    abstract fun bindHandDetector(mediaPipeHandDetector: MediaPipeHandDetector): HandDetector

}