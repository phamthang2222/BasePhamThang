package com.phamthang.launcher.domain.repository

import android.graphics.Bitmap

/**
 * Nguồn ảnh hình nền để làm kính mờ.
 *
 * Mặc định dùng hình nền launcher tự quản lý (LauncherWallpaperSource). SystemWallpaperSource
 * chỉ là dự phòng: chỉ đọc được trên Android 8.0 trở xuống hoặc khi máy cho phép (Android 13+
 * gần như luôn bị chặn). Khi không đọc được, kính chuyển sang chế độ pha màu trong suốt.
 */
interface WallpaperSource {
    /** Ảnh hình nền thu nhỏ để cạnh dài tối đa [maxSize] px, hoặc null nếu không đọc được. */
    suspend fun load(maxSize: Int): Bitmap?
}
