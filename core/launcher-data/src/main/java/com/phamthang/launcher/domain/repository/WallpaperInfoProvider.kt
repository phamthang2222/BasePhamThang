package com.phamthang.launcher.domain.repository

import android.graphics.Bitmap

/**
 * Thông tin về hình nền đang hiện mà hệ thống cho đọc không cần quyền (khác với chính tấm ảnh).
 * Mọi hàm đều gọi sang tiến trình hệ thống: không dùng ở luồng chính.
 */
interface WallpaperInfoProvider {
    /** Mã của hình nền màn hình chính; [NO_ID] (-1) nếu không đọc được. */
    fun id(): Int

    /** true nếu đang dùng hình nền động: chắc chắn không phải ảnh do launcher đặt. */
    fun isLive(): Boolean

    /** Màu chủ đạo của hình nền đang hiện; rỗng nếu máy cũ (trước Android 8.1) hoặc hệ thống chưa tính xong. */
    fun colors(): List<Int>

    /** Màu chủ đạo của [bitmap], tính bằng đúng cách hệ thống tính cho hình nền. */
    fun colorsOf(bitmap: Bitmap): List<Int>

    companion object {
        const val NO_ID = -1
    }
}
