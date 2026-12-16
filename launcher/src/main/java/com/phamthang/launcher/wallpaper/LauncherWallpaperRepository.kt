package com.phamthang.launcher.wallpaper

import android.graphics.Bitmap
import android.net.Uri

/**
 * Hình nền do launcher tự quản lý: lưu một bản ảnh trong bộ nhớ riêng của app (để làm kính mờ)
 * và đồng thời đặt làm hình nền hệ thống.
 */
interface LauncherWallpaperRepository {
    /** Đặt hình nền dải màu có sẵn, vẽ đúng kích thước màn hình. */
    suspend fun applyPreset(preset: WallpaperPreset, screenWidth: Int, screenHeight: Int): Result<Unit>

    /** Đặt ảnh người dùng chọn (Photo Picker), cắt giữa cho vừa màn hình. */
    suspend fun applyImage(uri: Uri, screenWidth: Int, screenHeight: Int): Result<Unit>

    /**
     * Ảnh hình nền launcher đã lưu, thu nhỏ để cạnh dài tối đa [maxSize]. Null nếu chưa chọn,
     * hoặc người dùng đã đổi hình nền ở chỗ khác (ảnh lưu không còn khớp hình nền hệ thống).
     */
    suspend fun loadCurrent(maxSize: Int): Bitmap?
}
