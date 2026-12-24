package com.phamthang.launcher.theme

import kotlinx.coroutines.flow.StateFlow

/** Persists and exposes the currently applied theme, icon pack, and wallpaper selections. */
interface LauncherThemeRepository {
    val state: StateFlow<AppliedThemeState>

    /** [version] là phiên bản của theme, cần cho bộ icon tải từ server. */
    suspend fun applyIconPack(packId: String, version: Int): Result<Unit>

    suspend fun resetIconPack(): Result<Unit>

    suspend fun setActiveWallpaperId(wallpaperId: String): Result<Unit>

    suspend fun setActiveThemeId(themeId: String): Result<Unit>

    /** Đặt theme cho các widget có key trong [widgetKeys]; [theme] null là về giao diện gốc. */
    suspend fun setWidgetTheme(widgetKeys: Set<String>, theme: WidgetThemeRef?): Result<Unit>
}
