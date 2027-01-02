package com.phamthang.base.data.wallpaper

import com.phamthang.base.domain.wallpaper.Wallpaper
import com.phamthang.base.domain.wallpaper.WallpaperSource

internal fun WallpaperEntity.toDomain() = Wallpaper(
    id = id,
    category = category,
    path = path,
    localPath = localPath,
    isDownloaded = state == WallpaperEntity.STATE_DOWNLOADED,
    source = if (typeFrom == WallpaperEntity.FROM_DEVICE) WallpaperSource.DEVICE else WallpaperSource.SERVER,
    isRewarded = isRewarded
)

internal fun Wallpaper.toEntity() = WallpaperEntity(
    id = id,
    category = category,
    path = path,
    localPath = localPath,
    state = if (isDownloaded) WallpaperEntity.STATE_DOWNLOADED else WallpaperEntity.STATE_DEFAULT,
    typeFrom = when (source) {
        WallpaperSource.SERVER -> WallpaperEntity.FROM_SERVER
        WallpaperSource.DEVICE -> WallpaperEntity.FROM_DEVICE
    },
    isRewarded = isRewarded
)

/** Null when the server sent an entry that cannot be shown. [saved] is what the device already has for it. */
internal fun WallpaperDto.toEntity(saved: WallpaperEntity?): WallpaperEntity? {
    return WallpaperEntity(
        id = id ?: return null,
        category = category ?: return null,
        path = path ?: return null,
        localPath = saved?.localPath,
        state = saved?.state ?: WallpaperEntity.STATE_DEFAULT,
        typeFrom = WallpaperEntity.FROM_SERVER,
        isRewarded = saved?.isRewarded ?: false
    )
}
