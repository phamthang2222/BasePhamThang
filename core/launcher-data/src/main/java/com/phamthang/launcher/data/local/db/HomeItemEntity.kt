package com.phamthang.launcher.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Một mục trên màn Home.
 * - Trang: vị trí theo ô [cellX], [cellY] và kích thước [spanX], [spanY].
 * - Dock và Thư viện: thứ tự theo [rank].
 */
@Entity(tableName = "home_items")
internal data class HomeItemEntity(
    @PrimaryKey val componentKey: String,
    val container: Int,
    val page: Int,
    val rank: Int,
    @ColumnInfo(defaultValue = "0") val cellX: Int = 0,
    @ColumnInfo(defaultValue = "0") val cellY: Int = 0,
    @ColumnInfo(defaultValue = "1") val spanX: Int = 1,
    @ColumnInfo(defaultValue = "1") val spanY: Int = 1,
    @ColumnInfo(defaultValue = "0") val itemType: Int = ITEM_TYPE_APP,
) {
    companion object {
        /** Nằm trên trang Home. */
        const val CONTAINER_PAGE = 0

        /** Nằm trên Dock. */
        const val CONTAINER_DOCK = 1

        /** Đã gỡ khỏi màn Home, chỉ còn trong Thư viện. */
        const val CONTAINER_LIBRARY_ONLY = 2

        const val ITEM_TYPE_APP = 0
    }
}
