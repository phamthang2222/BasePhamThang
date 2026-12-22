package com.phamthang.launcher.theme

import kotlinx.coroutines.flow.StateFlow

/** Persists and exposes the currently applied theme, icon pack, and wallpaper selections. */
interface LauncherThemeRepository {
    val state: StateFlow<AppliedThemeState>

    suspend fun applyIconPack(packId: String): Result<Unit>

    suspend fun resetIconPack(): Result<Unit>

    suspend fun setActiveWallpaperId(wallpaperId: String): Result<Unit>

    suspend fun setActiveThemeId(themeId: String): Result<Unit>
}
