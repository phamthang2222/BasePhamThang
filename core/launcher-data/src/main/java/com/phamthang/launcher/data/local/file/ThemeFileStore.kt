package com.phamthang.launcher.data.local.file

import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.IconSlot
import java.io.File

/**
 * Nơi cất ảnh theme đã tải, trong bộ nhớ riêng của app: `<root>/<id theme>/v<version>/<phần>/<ảnh>`.
 * Thư mục của một phần chỉ xuất hiện khi đã tải đủ ảnh, nên có thư mục nghĩa là dùng được.
 */
internal class ThemeFileStore(rootProvider: () -> File) {

    constructor(root: File) : this({ root })

    private val root: File by lazy(rootProvider)

    /** Thư mục icon của một theme. */
    fun iconDir(themeId: String, version: Int): File = File(versionDir(themeId, version), ICONS_DIR)

    /** Thư mục hình nền của một theme. */
    fun wallpaperDir(themeId: String, version: Int): File = File(versionDir(themeId, version), WALLPAPER_DIR)

    /** Thư mục ảnh nền widget loại [kind] của một theme, chứa đủ các cỡ. */
    fun widgetDir(themeId: String, version: Int, kind: WidgetKind): File =
        File(versionDir(themeId, version), WIDGET_DIR_PREFIX + kind.id)

    /** Icon riêng của [slot]; null nếu theme không có. */
    fun iconFile(themeId: String, version: Int, slot: IconSlot): File? =
        File(iconDir(themeId, version), slot.slotId).takeIf { it.isFile }

    /** Ô nền cho app không có icon riêng; null nếu theme không có. */
    fun iconBaseFile(themeId: String, version: Int): File? =
        File(iconDir(themeId, version), ICON_BASE).takeIf { it.isFile }

    /** Ảnh nền đã tải của widget loại [kind], theo từng cỡ. */
    fun widgetBackgrounds(themeId: String, version: Int, kind: WidgetKind): Map<WidgetSize, File> {
        val dir = widgetDir(themeId, version, kind)
        return kind.supportedSizes.associateWith { File(dir, it.name) }.filterValues { it.isFile }
    }

    /** Xoá mọi phần đã tải mà không nằm trong [keep], để theme cũ không chiếm bộ nhớ. */
    fun deleteExcept(keep: Set<File>) {
        root.listFiles().orEmpty().forEach { themeDir ->
            themeDir.listFiles().orEmpty().forEach { versionDir ->
                versionDir.listFiles().orEmpty().filter { it !in keep }.forEach { it.deleteRecursively() }
                // delete() chỉ xoá được thư mục rỗng, nên theme còn dùng không bị ảnh hưởng.
                versionDir.delete()
            }
            themeDir.delete()
        }
    }

    private fun versionDir(themeId: String, version: Int): File = File(File(root, safeName(themeId)), "v$version")

    /** Id do server đặt nên không dùng thẳng làm tên thư mục nếu có ký tự lạ (ví dụ "../"). */
    private fun safeName(themeId: String): String =
        if (SAFE_ID.matches(themeId)) themeId else HEX_PREFIX + themeId.toByteArray().joinToString("") { "%02x".format(it) }

    companion object {
        /** Tên file của ô nền icon; các icon khác đặt tên theo [IconSlot.slotId]. */
        const val ICON_BASE = "base"

        /** Tên file hình nền. */
        const val WALLPAPER_FILE = "wallpaper"

        private const val ICONS_DIR = "icons"
        private const val WALLPAPER_DIR = "wallpaper"
        private const val WIDGET_DIR_PREFIX = "widget_"
        private const val HEX_PREFIX = "x."
        private val SAFE_ID = Regex("[A-Za-z0-9_-]+")
    }
}
