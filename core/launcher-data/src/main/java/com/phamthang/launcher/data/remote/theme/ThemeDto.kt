package com.phamthang.launcher.data.remote.theme

import com.google.gson.annotations.SerializedName

/*
 * Dữ liệu thô của API getThemes. Mọi trường đều có thể thiếu hoặc null vì Gson không kiểm tra
 * null của Kotlin; ThemeMapper lọc rồi mới chuyển sang model cho giao diện dùng.
 */

/** Một category và các theme của nó. */
internal data class ThemeCategoryDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("themes") val themes: List<ThemeDto?>? = null,
)

/** Một theme; thiếu wallpaper, icons hoặc widgets nghĩa là theme không có phần đó. */
internal data class ThemeDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("version") val version: Int = 1,
    @SerializedName("thumbnail") val thumbnail: String? = null,
    @SerializedName("wallpaper") val wallpaper: ThemeWallpaperDto? = null,
    @SerializedName("icons") val icons: ThemeIconsDto? = null,
    @SerializedName("widgets") val widgets: ThemeWidgetsDto? = null,
)

/** Hình nền: ảnh đầy đủ và ảnh nhỏ để hiện trong danh sách. */
internal data class ThemeWallpaperDto(
    @SerializedName("url") val url: String? = null,
    @SerializedName("thumbnail") val thumbnail: String? = null,
)

/** Bộ icon: [base] là ô nền trống cho app không có icon riêng, [items] là key icon -> link ảnh. */
internal data class ThemeIconsDto(
    @SerializedName("base") val base: String? = null,
    @SerializedName("items") val items: Map<String, String?>? = null,
)

/** Bộ widget: [backgrounds] là loại widget -> cỡ ("2x2", "2x4", "4x4") -> link ảnh nền. */
internal data class ThemeWidgetsDto(
    @SerializedName("colors") val colors: WidgetColorsDto? = null,
    @SerializedName("backgrounds") val backgrounds: Map<String, Map<String, String?>?>? = null,
)

/** Màu chữ và chi tiết của widget, dạng "#RRGGBB" hoặc "#AARRGGBB". */
internal data class WidgetColorsDto(
    @SerializedName("primary") val primary: String? = null,
    @SerializedName("secondary") val secondary: String? = null,
    @SerializedName("accent") val accent: String? = null,
    @SerializedName("onAccent") val onAccent: String? = null,
    @SerializedName("surface") val surface: String? = null,
)
