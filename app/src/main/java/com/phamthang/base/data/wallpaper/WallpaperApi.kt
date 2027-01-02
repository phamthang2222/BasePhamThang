package com.phamthang.base.data.wallpaper

import retrofit2.http.GET

interface WallpaperApi {
    @GET("api/APP7_WallpaperLauncher/all")
    suspend fun getAll(): List<WallpaperDto>
}
