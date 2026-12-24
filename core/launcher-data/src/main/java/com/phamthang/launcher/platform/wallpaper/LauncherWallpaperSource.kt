package com.phamthang.launcher.platform.wallpaper

import android.graphics.Bitmap
import com.phamthang.launcher.domain.repository.WallpaperSource
import javax.inject.Inject
import com.phamthang.launcher.domain.repository.LauncherWallpaperRepository

/**
 * Nguồn ảnh cho kính mờ: ưu tiên hình nền launcher đã lưu (đọc được trên mọi bản Android);
 * nếu chưa chọn hình nền trong launcher thì thử đọc hình nền hệ thống.
 */
internal class LauncherWallpaperSource @Inject constructor(
    private val repository: LauncherWallpaperRepository,
    private val systemSource: SystemWallpaperSource,
) : WallpaperSource {

    override suspend fun load(maxSize: Int): Bitmap? =
        repository.loadCurrent(maxSize) ?: systemSource.load(maxSize)
}
