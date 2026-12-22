package com.phamthang.launcher.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Một app người dùng đã ẩn; [componentKey] = "package/activity", giống key của app trong bố cục. */
@Entity(tableName = "hidden_apps")
data class HiddenAppEntity(
    @PrimaryKey val componentKey: String,
)
