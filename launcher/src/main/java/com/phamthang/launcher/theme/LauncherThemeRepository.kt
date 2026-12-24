package com.phamthang.launcher.theme

import com.phamthang.launcher.model.WidgetKind
import kotlinx.coroutines.flow.StateFlow

/** Persists and exposes the currently applied theme, icon pack, and wallpaper selections. */
interface LauncherThemeRepository {
    val state: StateFlow<AppliedThemeState>

    /** [version] là phiên bản của theme, cần cho bộ icon tải từ server. */
    suspend fun applyIconPack(packId: String, version: Int): Result<Unit>

    suspend fun resetIconPack(): Result<Unit>

    suspend fun setActiveWallpaperId(wallpaperId: String): Result<Unit>

    suspend fun setActiveThemeId(themeId: String): Result<Unit>

    /**
     * Đặt theme cho các widget có key trong [widgetKeys] và cho widget thuộc [kinds] thêm sau này;
     * [theme] null là về giao diện gốc.
     */
    suspend fun setWidgetTheme(widgetKeys: Set<String>, kinds: Set<WidgetKind>, theme: WidgetThemeRef?): Result<Unit>

    /** Widget thêm sau này, loại nào cũng theo [theme]; null là giao diện gốc. Widget đang có trên Home giữ nguyên. */
    suspend fun setNewWidgetTheme(theme: WidgetThemeRef?): Result<Unit>

    /** Gán theme đang áp dụng cho widget [widgetKey] vừa được thêm; gọi trước khi widget hiện trên Home. */
    suspend fun assignThemeToNewWidget(widgetKey: String): Result<Unit>
}
