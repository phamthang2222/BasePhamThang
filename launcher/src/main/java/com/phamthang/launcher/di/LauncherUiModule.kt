package com.phamthang.launcher.di

import com.phamthang.launcher.domain.repository.BackdropRefresher
import com.phamthang.launcher.presentation.glass.GlassBackdrop
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** UI-layer DI bindings kept separate from the data modules for future :core:launcher-data split. */
@Module
@InstallIn(SingletonComponent::class)
abstract class LauncherUiModule {

    @Binds
    abstract fun bindBackdropRefresher(impl: GlassBackdrop): BackdropRefresher
}
