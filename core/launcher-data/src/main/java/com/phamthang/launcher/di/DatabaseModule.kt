package com.phamthang.launcher.di

import android.content.Context
import androidx.room.Room
import com.phamthang.launcher.data.local.db.HiddenAppDao
import com.phamthang.launcher.data.local.db.HomeItemDao
import com.phamthang.launcher.data.local.db.LauncherDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    @JvmName("provideLauncherDatabase")
    internal fun provideLauncherDatabase(@ApplicationContext context: Context): LauncherDatabase =
        Room.databaseBuilder(context, LauncherDatabase::class.java, "launcher_database")
            .addMigrations(LauncherDatabase.MIGRATION_1_2, LauncherDatabase.MIGRATION_2_3)
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()

    @Provides
    @Singleton
    @JvmName("provideHomeItemDao")
    internal fun provideHomeItemDao(database: LauncherDatabase): HomeItemDao = database.homeItemDao()

    @Provides
    @Singleton
    @JvmName("provideHiddenAppDao")
    internal fun provideHiddenAppDao(database: LauncherDatabase): HiddenAppDao = database.hiddenAppDao()
}
