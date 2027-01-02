package com.phamthang.base.domain.wallpaper

data class Wallpaper(
    val id: Int,
    val category: String,
    val path: String,
    val localPath: String? = null,
    val isDownloaded: Boolean = false,
    val source: WallpaperSource = WallpaperSource.SERVER,
    val isRewarded: Boolean = false
) {
    /** The downloaded file when there is one, otherwise the address on the server. */
    val displayPath: String
        get() = localPath ?: path

    val type: WallpaperType
        get() = when {
            path.endsWith(".mp4", ignoreCase = true) -> WallpaperType.VIDEO
            path.endsWith(".gif", ignoreCase = true) -> WallpaperType.GIF
            else -> WallpaperType.PHOTO
        }
}

enum class WallpaperSource { SERVER, DEVICE }

enum class WallpaperType { PHOTO, GIF, VIDEO }
