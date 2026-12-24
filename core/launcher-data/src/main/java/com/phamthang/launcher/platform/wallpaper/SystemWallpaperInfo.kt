package com.phamthang.launcher.platform.wallpaper

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import com.phamthang.launcher.domain.repository.WallpaperInfoProvider
import javax.inject.Inject

/**
 * Thông tin về hình nền đang hiện mà hệ thống cho đọc không cần quyền (khác với chính tấm ảnh).
 * Mọi hàm đều gọi sang tiến trình hệ thống: không dùng ở luồng chính.
 */
internal class SystemWallpaperInfo @Inject constructor(
    @ApplicationContext private val context: Context,
) : WallpaperInfoProvider {
    private val manager: WallpaperManager get() = WallpaperManager.getInstance(context)

    /** Mã của hình nền màn hình chính; -1 nếu không đọc được. */
    override fun id(): Int = runCatching { manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(NO_ID)

    /** true nếu đang dùng hình nền động: chắc chắn không phải ảnh do launcher đặt. */
    override fun isLive(): Boolean = runCatching { manager.wallpaperInfo != null }.getOrDefault(false)

    /** Màu chủ đạo của hình nền đang hiện; rỗng nếu máy cũ (trước Android 8.1) hoặc hệ thống chưa tính xong. */
    override fun colors(): List<Int> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return emptyList()
        return runCatching { manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.toArgbList() }
            .getOrNull().orEmpty()
    }

    /** Màu chủ đạo của [bitmap], tính bằng đúng cách hệ thống tính cho hình nền. */
    override fun colorsOf(bitmap: Bitmap): List<Int> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return emptyList()
        return runCatching { WallpaperColors.fromBitmap(bitmap).toArgbList() }.getOrDefault(emptyList())
    }

    @RequiresApi(Build.VERSION_CODES.O_MR1)
    private fun WallpaperColors.toArgbList(): List<Int> =
        listOfNotNull(primaryColor, secondaryColor, tertiaryColor).map { it.toArgb() }

    companion object {
        const val NO_ID = WallpaperInfoProvider.NO_ID
    }
}
