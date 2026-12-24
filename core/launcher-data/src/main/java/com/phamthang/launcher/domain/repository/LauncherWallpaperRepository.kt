package com.phamthang.launcher.domain.repository

import android.graphics.Bitmap
import android.net.Uri
import com.phamthang.launcher.domain.model.wallpaper.WallpaperPreset

/**
 * Hình nền do launcher tự quản lý: lưu một bản ảnh trong bộ nhớ riêng của app (để làm kính mờ)
 * và đồng thời đặt làm hình nền hệ thống.
 */
interface LauncherWallpaperRepository {
    /**
     * Đặt hình nền dải màu có sẵn, vẽ đúng kích thước màn hình.
     * [alsoLockScreen] = true: đặt luôn cho màn khóa (dùng ở màn chọn hình nền lúc cài đặt lần đầu).
     */
    suspend fun applyPreset(
        preset: WallpaperPreset,
        screenWidth: Int,
        screenHeight: Int,
        alsoLockScreen: Boolean = false,
    ): Result<Unit>

    /** Đặt ảnh người dùng chọn (Photo Picker), cắt giữa cho vừa màn hình. */
    suspend fun applyImage(
        uri: Uri,
        screenWidth: Int,
        screenHeight: Int,
        alsoLockScreen: Boolean = false,
    ): Result<Unit>

    /** Đặt ảnh hình nền từ assets (theme), giải mã giảm mẫu và cắt giữa cho vừa màn hình. */
    suspend fun applyAsset(
        assetPath: String,
        screenWidth: Int,
        screenHeight: Int,
        alsoLockScreen: Boolean = true,
    ): Result<Unit>

    /**
     * Ảnh hình nền launcher đã lưu, thu nhỏ để cạnh dài tối đa [maxSize]. Null nếu chưa chọn,
     * hoặc người dùng đã đổi hình nền ở chỗ khác (ảnh lưu không còn khớp hình nền hệ thống).
     */
    suspend fun loadCurrent(maxSize: Int): Bitmap?
}
