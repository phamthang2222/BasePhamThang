package com.phamthang.launcher.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Một app người dùng đã ẩn; [componentKey] = "package/activity", giống key của app trong bố cục. */
@Entity(tableName = "hidden_apps")
internal data class HiddenAppEntity(
    @PrimaryKey val componentKey: String,
)
