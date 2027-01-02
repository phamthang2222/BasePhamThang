package com.phamthang.base.domain.wallpaper

import kotlinx.coroutines.flow.Flow

/** The base's sample of a repository: what is on the device is the truth, and [refresh] brings it up to date. */
interface WallpaperRepository {
    fun observeAll(): Flow<List<Wallpaper>>

    fun observeCategory(category: String): Flow<List<Wallpaper>>

    /** Gets the list from the server. Keeps what was downloaded or unlocked on this device. */
    suspend fun refresh(): Result<Unit>

    suspend fun save(wallpaper: Wallpaper): Result<Unit>

    suspend fun setRewarded(id: Int, isRewarded: Boolean): Result<Unit>

    suspend fun unlockCategory(category: String): Result<Unit>
}
