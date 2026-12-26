package com.phamthang.base.di

import com.phamthang.base.data.effect.EffectChoiceRepositoryImpl
import com.phamthang.base.data.hand.HandDetector
import com.phamthang.base.data.hand.MediaPipeHandDetector
import com.phamthang.base.data.video.VideoStore
import com.phamthang.base.data.video.VideoStoreImpl
import com.phamthang.base.domain.effect.EffectChoiceRepository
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
    abstract fun bindEffectChoiceRepository(
        effectChoiceRepositoryImpl: EffectChoiceRepositoryImpl
    ): EffectChoiceRepository

    // Not a singleton: every camera screen loads and closes its own model.
    @Binds
    abstract fun bindHandDetector(mediaPipeHandDetector: MediaPipeHandDetector): HandDetector

}