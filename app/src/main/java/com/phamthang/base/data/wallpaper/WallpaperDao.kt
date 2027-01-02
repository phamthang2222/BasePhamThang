package com.phamthang.base.data.wallpaper

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WallpaperDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallpaper: WallpaperEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(wallpapers: List<WallpaperEntity>)

    @Query("SELECT * FROM WALLPAPER_TABLE")
    fun observeAll(): Flow<List<WallpaperEntity>>

    @Query("SELECT * FROM WALLPAPER_TABLE WHERE category = :category")
    fun observeCategory(category: String): Flow<List<WallpaperEntity>>

    @Query("SELECT * FROM WALLPAPER_TABLE")
    suspend fun getAll(): List<WallpaperEntity>

    @Query("UPDATE WALLPAPER_TABLE SET isRewarded = :isRewarded WHERE id = :id")
    suspend fun setRewarded(id: Int, isRewarded: Boolean)

    @Query("UPDATE WALLPAPER_TABLE SET isRewarded = 1 WHERE category = :category")
    suspend fun unlockCategory(category: String)
}
