package com.phamthang.launcher.theme.server

import androidx.annotation.ColorInt
import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.model.WidgetSize
import com.phamthang.launcher.theme.IconSlot

/** Toàn bộ danh mục theme lấy từ server, giữ nguyên thứ tự server trả về. */
data class ThemeCatalog(
    val categories: List<ThemeCategory>,
    val themes: List<ThemeItem>,
)

/** Một category trên thanh lọc. "All" không nằm trong danh sách, giao diện tự thêm. */
data class ThemeCategory(val id: String, val name: String)

/**
 * Một theme. Phần nào null thì theme không xuất hiện ở tab tương ứng.
 * [version] tăng khi server thay ảnh, để biết mà tải lại.
 */
data class ThemeItem(
    val id: String,
    val name: String,
    val categoryId: String,
    val version: Int,
    val thumbnail: String,
    val wallpaper: WallpaperItem?,
    val iconPack: IconPackItem?,
    val widgetSet: WidgetSetItem?,
)

/** Hình nền của theme [themeId]. */
data class WallpaperItem(
    val themeId: String,
    val name: String,
    val categoryId: String,
    val url: String,
    val thumbnail: String,
)

/** Bộ icon của theme [themeId]; [baseUrl] là ô nền trống cho app không có icon riêng. */
data class IconPackItem(
    val themeId: String,
    val name: String,
    val categoryId: String,
    val baseUrl: String?,
    val icons: Map<IconSlot, String>,
)

/**
 * Bộ widget của theme [themeId]: màu dùng chung và ảnh nền theo từng loại, từng cỡ.
 * [colors] null là giao diện gốc của app (theme có sẵn), khi đó không có ảnh nền.
 */
data class WidgetSetItem(
    val themeId: String,
    val name: String,
    val categoryId: String,
    val colors: WidgetColors?,
    val backgrounds: Map<WidgetBackgroundKey, String>,
)

/** Khoá tra ảnh nền widget. */
data class WidgetBackgroundKey(val kind: WidgetKind, val size: WidgetSize)

/**
 * Màu của widget: [primary] chữ chính, [secondary] chữ phụ và vòng pin, [accent] ô ngày hôm nay và
 * kim giây, [onAccent] chữ trên nền accent, [surface] nền bảng lịch (có thể trong suốt một phần).
 */
data class WidgetColors(
    @param:ColorInt val primary: Int,
    @param:ColorInt val secondary: Int,
    @param:ColorInt val accent: Int,
    @param:ColorInt val onAccent: Int,
    @param:ColorInt val surface: Int,
)
