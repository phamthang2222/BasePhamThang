package com.phamthang.launcher.wallpaper

import androidx.annotation.StringRes
import com.phamthang.launcher.R

/**
 * Hình nền dải màu có sẵn của launcher (tự vẽ, không dùng ảnh bản quyền).
 * [colors] vẽ theo đường chéo từ trên trái xuống dưới phải; [glowColor] là quầng sáng mềm ở góc trên.
 */
data class WallpaperPreset(
    val id: String,
    @StringRes val nameRes: Int,
    val colors: List<Int>,
    val glowColor: Int,
)

/** Danh sách hình nền có sẵn, theo thứ tự hiện trong bảng chọn. */
object WallpaperPresets {
    val ALL: List<WallpaperPreset> = listOf(
        WallpaperPreset(
            "dusk", R.string.launcher_wallpaper_dusk,
            listOf(0xFF5E3A9E.toInt(), 0xFF2B5876.toInt(), 0xFF0F2027.toInt()), 0x66FF8AD8,
        ),
        WallpaperPreset(
            "ocean", R.string.launcher_wallpaper_ocean,
            listOf(0xFF6DD5ED.toInt(), 0xFF1E90C8.toInt(), 0xFF0F4C81.toInt()), 0x66FFFFFF,
        ),
        WallpaperPreset(
            "sunset", R.string.launcher_wallpaper_sunset,
            listOf(0xFFFFB47B.toInt(), 0xFFFF7E5F.toInt(), 0xFF8E54E9.toInt()), 0x66FFF3B0,
        ),
        WallpaperPreset(
            "forest", R.string.launcher_wallpaper_forest,
            listOf(0xFF71B280.toInt(), 0xFF2F7F6F.toInt(), 0xFF134E5E.toInt()), 0x55D4FFB8,
        ),
        WallpaperPreset(
            "blossom", R.string.launcher_wallpaper_blossom,
            listOf(0xFFFFDDE1.toInt(), 0xFFEE9CA7.toInt(), 0xFF8360C3.toInt()), 0x66FFFFFF,
        ),
        WallpaperPreset(
            "graphite", R.string.launcher_wallpaper_graphite,
            listOf(0xFF4B4E52.toInt(), 0xFF2C2E31.toInt(), 0xFF141516.toInt()), 0x40A0B4FF,
        ),
    )
}
