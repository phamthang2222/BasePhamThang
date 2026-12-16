package com.phamthang.base.room_database.launcher

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "home_items")
data class HomeItemEntity(
    @PrimaryKey val componentKey: String,
    val container: Int,
    val page: Int,
    val rank: Int,
) {
    companion object {
        const val CONTAINER_PAGE = 0
        const val CONTAINER_DOCK = 1
        const val CONTAINER_LIBRARY_ONLY = 2
    }
}
