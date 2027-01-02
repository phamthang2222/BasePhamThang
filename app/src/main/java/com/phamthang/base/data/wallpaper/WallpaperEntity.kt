package com.phamthang.base.data.wallpaper

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Keep the names and the order of the columns: installed apps already have this table. */
@Entity(tableName = "WALLPAPER_TABLE")
data class WallpaperEntity(
    @PrimaryKey
    val id: Int,
    val category: String,
    val path: String,
    val localPath: String?,
    val state: Int,
    val typeFrom: String,
    val isRewarded: Boolean
) {
    companion object {
        const val STATE_DEFAULT = 0
        const val STATE_DOWNLOADED = 1

        /** Spelled this way in the databases of installed apps. */
        const val FROM_SERVER = "FROM_SEVER"
        const val FROM_DEVICE = "FROM_DEVICE"
    }
}
