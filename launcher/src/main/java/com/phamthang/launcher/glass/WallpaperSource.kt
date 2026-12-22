package com.phamthang.launcher.glass

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Nguồn ảnh hình nền để làm kính mờ.
 *
 * Mặc định dùng hình nền launcher tự quản lý (LauncherWallpaperSource). [SystemWallpaperSource]
 * chỉ là dự phòng: chỉ đọc được trên Android 8.0 trở xuống hoặc khi máy cho phép (Android 13+
 * gần như luôn bị chặn). Khi không đọc được, kính chuyển sang chế độ pha màu trong suốt.
 */
interface WallpaperSource {
    /** Ảnh hình nền thu nhỏ để cạnh dài tối đa [maxSize] px, hoặc null nếu không đọc được. */
    suspend fun load(maxSize: Int): Bitmap?
}

/** Đọc hình nền hệ thống (chỉ là dự phòng, xem [WallpaperSource]). */
class SystemWallpaperSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : WallpaperSource {

    // Không khai báo quyền đọc hình nền: máy chặn thì runCatching trả về null và kính dùng màu trong suốt.
    @SuppressLint("MissingPermission")
    override suspend fun load(maxSize: Int): Bitmap? {
        val drawable = runCatching { WallpaperManager.getInstance(context).peekDrawable() }.getOrNull() ?: return null
        return runCatching { drawable.toScaledBitmap(maxSize) }.getOrNull()
    }

    /** Đổi sang bitmap thu nhỏ để cạnh dài tối đa [maxSize]. */
    private fun Drawable.toScaledBitmap(maxSize: Int): Bitmap? {
        val sourceWidth = if (this is BitmapDrawable) bitmap?.width ?: intrinsicWidth else intrinsicWidth
        val sourceHeight = if (this is BitmapDrawable) bitmap?.height ?: intrinsicHeight else intrinsicHeight
        if (sourceWidth <= 0 || sourceHeight <= 0) return null
        val scale = minOf(1f, maxSize.toFloat() / maxOf(sourceWidth, sourceHeight))
        val width = (sourceWidth * scale).toInt().coerceAtLeast(1)
        val height = (sourceHeight * scale).toInt().coerceAtLeast(1)
        if (this is BitmapDrawable) {
            val source = bitmap ?: return null
            return Bitmap.createScaledBitmap(source, width, height, true)
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        setBounds(0, 0, width, height)
        draw(Canvas(result))
        return result
    }
}
