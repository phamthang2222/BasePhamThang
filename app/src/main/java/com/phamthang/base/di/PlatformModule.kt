package com.phamthang.base.di

import com.phamthang.base.domain.repository.AppRouter
import com.phamthang.base.domain.repository.BatteryStatusProvider
import com.phamthang.base.domain.repository.NetworkMonitor
import com.phamthang.base.navigation.AppRouterImpl
import com.phamthang.base.platform.battery.AndroidBatteryStatusProvider
import com.phamthang.base.platform.network.AndroidNetworkMonitor
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlatformModule {

    @Binds
    @Singleton
    abstract fun bindNetworkMonitor(
        networkMonitor: AndroidNetworkMonitor,
    ): NetworkMonitor

    @Binds
    @Singleton
    abstract fun bindBatteryStatusProvider(
        batteryStatusProvider: AndroidBatteryStatusProvider,
    ): BatteryStatusProvider

    @Binds
    @Singleton
    abstract fun bindAppRouter(
        appRouter: AppRouterImpl,
    ): AppRouter
}
