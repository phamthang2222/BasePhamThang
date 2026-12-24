package com.phamthang.launcher.domain.logic

import com.phamthang.launcher.domain.model.theme.IconChoice
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.domain.model.theme.ThemeItem
import com.phamthang.launcher.domain.model.theme.withFallback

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
