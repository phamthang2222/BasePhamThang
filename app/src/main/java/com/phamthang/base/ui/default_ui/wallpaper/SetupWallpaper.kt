package com.phamthang.base.ui.default_ui.wallpaper

import androidx.annotation.StringRes
import com.phamthang.base.R
import com.phamthang.launcher.domain.model.theme.BundledTheme

/** Một hình nền trong màn "Select wallpaper": ảnh ở [assetPath] trong assets, tên đọc cho TalkBack là [nameRes]. */
data class SetupWallpaper(
    val assetPath: String,
    @StringRes val nameRes: Int,
) {
    /** Link để Glide đọc ảnh từ assets. */
    val imageUrl: String get() = BundledTheme.ASSET_URL + assetPath
}

/** 4 hình nền trong assets/theme/wallpapers, theo thứ tự hiện trong carousel. */
object SetupWallpapers {

    /** Tăng số này khi thay ảnh mà giữ nguyên tên file, để Glide bỏ bản đã lưu. */
    const val IMAGE_VERSION = 1

    val ALL: List<SetupWallpaper> = listOf(
        SetupWallpaper(BundledTheme.WALLPAPER_ASSET, R.string.setup_wallpaper_waves),
        SetupWallpaper("theme/wallpapers/jade_peaks.png", R.string.setup_wallpaper_jade_peaks),
        SetupWallpaper("theme/wallpapers/solar_dunes.png", R.string.setup_wallpaper_solar_dunes),
        SetupWallpaper("theme/wallpapers/violet_orbit.png", R.string.setup_wallpaper_violet_orbit),
    )
}
