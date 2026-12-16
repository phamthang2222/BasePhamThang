package com.phamthang.base.room_database.launcher

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class HomeItemDao {

    @Query("SELECT * FROM home_items ORDER BY container, page, `rank`")
    abstract suspend fun getAll(): List<HomeItemEntity>

    @Query("DELETE FROM home_items")
    abstract suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(items: List<HomeItemEntity>)

    @Transaction
    open suspend fun replaceAll(items: List<HomeItemEntity>) {
        clear()
        insertAll(items)
    }
}
