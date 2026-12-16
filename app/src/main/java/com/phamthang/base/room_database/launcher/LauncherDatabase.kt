package com.phamthang.base.room_database.launcher

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [HomeItemEntity::class], version = 1, exportSchema = false)
abstract class LauncherDatabase : RoomDatabase() {
    abstract fun homeItemDao(): HomeItemDao
}
