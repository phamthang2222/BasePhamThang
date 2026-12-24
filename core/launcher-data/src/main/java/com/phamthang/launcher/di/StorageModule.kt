package com.phamthang.launcher.di

import android.content.Context
import com.google.gson.Gson
import com.phamthang.launcher.common.LauncherGson
import com.phamthang.launcher.data.local.file.ThemeJsonCache
import com.phamthang.launcher.data.local.file.ThemeFileStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {

    /** Bản JSON theme gần nhất, lưu trong bộ nhớ riêng của app (trì hoãn gọi filesDir tới khi đọc/ghi). */
    @Provides
    @Singleton
    @JvmName("provideThemeJsonCache")
    internal fun provideThemeJsonCache(
        @ApplicationContext context: Context,
        @LauncherGson gson: Gson,
    ): ThemeJsonCache =
        ThemeJsonCache({ File(context.filesDir, "theme/catalog.json") }, gson)

    /** Ảnh theme đã tải, trong bộ nhớ riêng của app (trì hoãn gọi filesDir tới khi đọc/ghi). */
    @Provides
    @Singleton
    @JvmName("provideThemeFileStore")
    internal fun provideThemeFileStore(@ApplicationContext context: Context): ThemeFileStore =
        ThemeFileStore { File(context.filesDir, "theme/downloads") }
}
