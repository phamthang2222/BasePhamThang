package com.phamthang.launcher.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

/** Truy vấn bảng bố cục màn Home. */
@Dao
internal abstract class HomeItemDao {

    /** Mọi mục trên màn Home, theo thứ tự trang. */
    @Query("SELECT * FROM home_items ORDER BY container, page, `rank`")
    abstract suspend fun getAll(): List<HomeItemEntity>

    @Query("DELETE FROM home_items")
    abstract suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(items: List<HomeItemEntity>)

    /** Thay toàn bộ bố cục trong một giao dịch: lỗi giữa chừng thì bố cục cũ vẫn còn nguyên. */
    @Transaction
    open suspend fun replaceAll(items: List<HomeItemEntity>) {
        clear()
        insertAll(items)
    }
}
