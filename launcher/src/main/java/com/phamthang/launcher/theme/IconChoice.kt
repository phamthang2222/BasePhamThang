package com.phamthang.launcher.theme

import com.phamthang.launcher.theme.server.ThemeItem

/** Một icon trong bộ của theme [themeId] mà người dùng có thể chọn cho một app bất kỳ. */
data class IconChoice(
    val themeId: String,
    val version: Int,
    val slot: IconSlot,
    val url: String,
)

/** Gom icon của mọi theme thành một danh sách để chọn cho một app. */
object IconChoices {

    /**
     * Mọi icon trong [themes]. Icon hợp với app (cùng loại [slot]) của từng theme đứng trước,
     * sau đó là các icon còn lại, lần lượt theo từng theme. [slot] null nghĩa là app không thuộc loại nào.
     */
    fun of(themes: List<ThemeItem>, slot: IconSlot?): List<IconChoice> {
        val all = themes.flatMap { theme ->
            IconSlot.entries.mapNotNull { entry ->
                theme.iconPack?.icons?.get(entry)?.let { IconChoice(theme.id, theme.version, entry, it) }
            }
        }
        val matched = all.groupBy { it.themeId }.values.mapNotNull { icons ->
            slot?.withFallback()?.firstNotNullOfOrNull { wanted -> icons.firstOrNull { it.slot == wanted } }
        }
        return matched + (all - matched.toSet())
    }
}

/** Các loại icon dùng được cho loại này, hợp nhất đứng trước: theme thường chỉ có icon Mail chung cho Gmail. */
fun IconSlot.withFallback(): List<IconSlot> =
    if (this == IconSlot.GMAIL) listOf(IconSlot.GMAIL, IconSlot.MAIL) else listOf(this)
