package com.phamthang.launcher.domain.usecase

import android.net.Uri
import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.domain.model.home.PageTransition
import com.phamthang.launcher.domain.repository.LauncherSettingsRepository
import com.phamthang.launcher.domain.repository.LauncherWallpaperRepository
import com.phamthang.launcher.domain.model.wallpaper.WallpaperPreset
import javax.inject.Inject

/** Cập nhật tuỳ chọn hiển thị và hình nền của launcher. */
class LauncherAppearanceUseCase @Inject constructor(
    private val settingsRepository: LauncherSettingsRepository,
    private val wallpaperRepository: LauncherWallpaperRepository,
) {
    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings): Result<Unit> =
        settingsRepository.update(transform)

    suspend fun setPageTransition(transition: PageTransition): Result<Unit> =
        settingsRepository.update { it.copy(transition = transition) }

    suspend fun applyWallpaperPreset(
        preset: WallpaperPreset,
        screenWidth: Int,
        screenHeight: Int,
    ): Result<Unit> = wallpaperRepository.applyPreset(preset, screenWidth, screenHeight)

    suspend fun applyWallpaperImage(
        uri: Uri,
        screenWidth: Int,
        screenHeight: Int,
    ): Result<Unit> = wallpaperRepository.applyImage(uri, screenWidth, screenHeight)
}
