package com.phamthang.launcher.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Truy vấn bảng các app đang ẩn. */
@Dao
internal interface HiddenAppDao {

    /** Key của các app đang ẩn; phát lại mỗi khi bảng thay đổi. */
    @Query("SELECT componentKey FROM hidden_apps")
    fun observeKeys(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(app: HiddenAppEntity)

    @Query("DELETE FROM hidden_apps WHERE componentKey = :key")
    suspend fun delete(key: String)
}
