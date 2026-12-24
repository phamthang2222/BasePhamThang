package com.phamthang.launcher.data.mapper

import com.phamthang.launcher.data.remote.theme.ThemeCategoryDto
import com.phamthang.launcher.data.remote.theme.ThemeDto
import com.phamthang.launcher.data.remote.theme.ThemeIconsDto
import com.phamthang.launcher.data.remote.theme.ThemeWallpaperDto
import com.phamthang.launcher.data.remote.theme.ThemeWidgetsDto
import com.phamthang.launcher.data.remote.theme.WidgetColorsDto
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.IconPackItem
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.domain.model.theme.ThemeCatalog
import com.phamthang.launcher.domain.model.theme.ThemeCategory
import com.phamthang.launcher.domain.model.theme.ThemeItem
import com.phamthang.launcher.domain.model.theme.WallpaperItem
import com.phamthang.launcher.domain.model.theme.WidgetBackgroundKey
import com.phamthang.launcher.domain.model.theme.WidgetColors
import com.phamthang.launcher.domain.model.theme.WidgetSetItem

/**
 * Chuyển dữ liệu thô của server sang model của app.
 * Mục thiếu, key lạ hoặc link hỏng chỉ bị bỏ riêng mục đó, không làm hỏng cả danh sách.
 */
internal object ThemeMapper {

    private val WIDGET_KINDS = mapOf(
        "battery" to WidgetKind.BATTERY,
        "calendar" to WidgetKind.CALENDAR,
        "analog_clock" to WidgetKind.ANALOG_CLOCK,
        "date_time" to WidgetKind.CLOCK,
        "app" to WidgetKind.APP_SUGGESTIONS,
    )

    private val WIDGET_SIZES = mapOf(
        "2x2" to WidgetSize.SMALL,
        "2x4" to WidgetSize.MEDIUM,
        "4x4" to WidgetSize.LARGE,
    )

    private val HEX_COLOR = Regex("#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})")
    private val HTTP_URL = Regex("(https?://)(\\S+)", RegexOption.IGNORE_CASE)
    private val REPEATED_SLASH = Regex("/{2,}")
    private const val RGB_LENGTH = 6
    private const val OPAQUE = 0xFF000000L

    /** Chuyển cả danh sách; category không còn theme hợp lệ nào thì bị bỏ, theme trùng id giữ bản đầu. */
    fun toCatalog(categories: List<ThemeCategoryDto?>): ThemeCatalog {
        val seenThemeIds = mutableSetOf<String>()
        val validCategories = mutableListOf<ThemeCategory>()
        val validThemes = mutableListOf<ThemeItem>()
        categories.filterNotNull().forEach { dto ->
            val category = toCategory(dto) ?: return@forEach
            val themes = dto.themes.orEmpty()
                .mapNotNull { theme -> theme?.let { toTheme(it, category.id) } }
                .filter { seenThemeIds.add(it.id) }
            if (themes.isEmpty()) return@forEach
            if (validCategories.none { it.id == category.id }) validCategories += category
            validThemes += themes
        }
        return ThemeCatalog(validCategories, validThemes)
    }

    private fun toCategory(dto: ThemeCategoryDto): ThemeCategory? {
        val id = dto.id.cleaned() ?: return null
        val name = dto.name.cleaned() ?: return null
        return ThemeCategory(id, name)
    }

    /** Null nếu thiếu id, tên, không có ảnh đại diện, hoặc không có phần nào để áp dụng. */
    private fun toTheme(dto: ThemeDto, categoryId: String): ThemeItem? {
        val id = dto.id.cleaned() ?: return null
        val name = dto.name.cleaned() ?: return null
        val wallpaper = dto.wallpaper?.let { toWallpaper(it, id, name, categoryId) }
        val iconPack = dto.icons?.let { toIconPack(it, id, name, categoryId) }
        val widgetSet = dto.widgets?.let { toWidgetSet(it, id, name, categoryId) }
        if (wallpaper == null && iconPack == null && widgetSet == null) return null
        // Thiếu ảnh đại diện thì dùng tạm ảnh nhỏ của wallpaper.
        val thumbnail = toUrl(dto.thumbnail) ?: wallpaper?.thumbnail ?: return null
        return ThemeItem(id, name, categoryId, dto.version, thumbnail, wallpaper, iconPack, widgetSet)
    }

    private fun toWallpaper(
        dto: ThemeWallpaperDto,
        themeId: String,
        name: String,
        categoryId: String,
    ): WallpaperItem? {
        val url = toUrl(dto.url) ?: return null
        return WallpaperItem(themeId, name, categoryId, url, toUrl(dto.thumbnail) ?: url)
    }

    /** Null nếu không có icon nào app nhận ra. */
    private fun toIconPack(dto: ThemeIconsDto, themeId: String, name: String, categoryId: String): IconPackItem? {
        val icons = dto.items.orEmpty().mapNotNull { (key, value) ->
            val slot = IconSlot.fromSlotId(key) ?: return@mapNotNull null
            toUrl(value)?.let { slot to it }
        }.toMap()
        if (icons.isEmpty()) return null
        return IconPackItem(themeId, name, categoryId, toUrl(dto.base), icons)
    }

    /** Null nếu thiếu màu chính hoặc không có ảnh nền nào hợp lệ. */
    private fun toWidgetSet(dto: ThemeWidgetsDto, themeId: String, name: String, categoryId: String): WidgetSetItem? {
        val colors = dto.colors?.let(::toColors) ?: return null
        val backgrounds = dto.backgrounds.orEmpty().flatMap { (kindKey, sizes) ->
            val kind = WIDGET_KINDS[kindKey] ?: return@flatMap emptyList()
            sizes.orEmpty().mapNotNull { (sizeKey, value) ->
                val size = WIDGET_SIZES[sizeKey]?.takeIf { it in kind.supportedSizes } ?: return@mapNotNull null
                toUrl(value)?.let { WidgetBackgroundKey(kind, size) to it }
            }
        }.toMap()
        if (backgrounds.isEmpty()) return null
        return WidgetSetItem(themeId, name, categoryId, colors, backgrounds)
    }

    /** Bắt buộc có primary và surface; màu còn lại nếu thiếu thì lấy theo màu gần nghĩa nhất. */
    private fun toColors(dto: WidgetColorsDto): WidgetColors? {
        val primary = toColor(dto.primary) ?: return null
        val surface = toColor(dto.surface) ?: return null
        val secondary = toColor(dto.secondary) ?: primary
        return WidgetColors(
            primary = primary,
            secondary = secondary,
            accent = toColor(dto.accent) ?: secondary,
            onAccent = toColor(dto.onAccent) ?: surface,
            surface = surface,
        )
    }

    /** Đọc "#RRGGBB" hoặc "#AARRGGBB"; tự viết thay cho Color.parseColor để unit test chạy được trên JVM. */
    private fun toColor(value: String?): Int? {
        val hex = value.cleaned()?.let(HEX_COLOR::matchEntire)?.groupValues?.get(1) ?: return null
        val number = hex.toLong(radix = 16)
        return (if (hex.length == RGB_LENGTH) number or OPAQUE else number).toInt()
    }

    /** Chỉ nhận link http(s); gộp dấu "/" thừa mà server đôi khi ghép vào đường dẫn. */
    private fun toUrl(value: String?): String? {
        val (scheme, rest) = value.cleaned()?.let(HTTP_URL::matchEntire)?.destructured ?: return null
        val path = rest.substringBefore('?')
        return scheme + path.replace(REPEATED_SLASH, "/") + rest.removePrefix(path)
    }

    private fun String?.cleaned(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}
