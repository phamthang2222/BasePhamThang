package com.phamthang.launcher.theme

import com.phamthang.launcher.theme.server.IconPackItem
import com.phamthang.launcher.theme.server.ThemeItem
import com.phamthang.launcher.theme.server.WallpaperItem
import com.phamthang.launcher.theme.server.WidgetSetItem

/**
 * Theme "Waves (Default)" đóng sẵn trong app, để luôn có một theme dùng được khi chưa có mạng.
 * Dùng chung model với theme của server, chỉ khác là link ảnh trỏ vào assets.
 */
object BundledTheme {

    /** Id đã được lưu trên máy người dùng từ các bản trước, không đổi. */
    const val ID = "azure_tide"

    /** Tên thư mục icon trong assets, cũng là id bộ icon đang lưu khi áp dụng theme này. */
    const val ICON_PACK_ID = "pack_01"

    /** Đường dẫn hình nền trong assets, dùng khi áp dụng. */
    const val WALLPAPER_ASSET = "theme/wallpapers/azure_tide.png"

    /** Phần đầu của mọi link ảnh trỏ vào assets. */
    const val ASSET_URL = "file:///android_asset/"

    private const val NAME = "Waves (Default)"

    /** Không thuộc category nào của server nên chỉ hiện ở "All". */
    private const val NO_CATEGORY = ""

    val item: ThemeItem = ThemeItem(
        id = ID,
        name = NAME,
        categoryId = NO_CATEGORY,
        version = 1,
        thumbnail = "${ASSET_URL}theme/previews/theme_azure_tide.png",
        wallpaper = WallpaperItem(
            themeId = ID,
            name = NAME,
            categoryId = NO_CATEGORY,
            url = ASSET_URL + WALLPAPER_ASSET,
            thumbnail = ASSET_URL + WALLPAPER_ASSET,
        ),
        iconPack = IconPackItem(
            themeId = ID,
            name = NAME,
            categoryId = NO_CATEGORY,
            baseUrl = null,
            icons = (IconSlot.entries - IconSlot.CALCULATOR)
                .associateWith { "${ASSET_URL}theme/icons/$ICON_PACK_ID/${it.slotId}.png" },
        ),
        // Widget của theme này chính là giao diện gốc; áp dụng là để đưa widget về như ban đầu.
        widgetSet = WidgetSetItem(
            themeId = ID,
            name = NAME,
            categoryId = NO_CATEGORY,
            colors = null,
            backgrounds = emptyMap(),
        ),
    )

    /** Id bộ icon của theme [themeId]: theme server dùng luôn id theme, theme có sẵn giữ id cũ. */
    fun iconPackIdOf(themeId: String): String = if (themeId == ID) ICON_PACK_ID else themeId
}
