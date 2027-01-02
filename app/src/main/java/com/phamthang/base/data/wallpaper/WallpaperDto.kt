package com.phamthang.base.data.wallpaper

import com.google.gson.annotations.SerializedName

/** Gson ignores Kotlin's null safety, so every field can be missing. */
data class WallpaperDto(
    @SerializedName("id") val id: Int?,
    @SerializedName("category") val category: String?,
    @SerializedName("path") val path: String?
)
