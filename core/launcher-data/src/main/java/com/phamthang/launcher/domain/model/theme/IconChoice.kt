package com.phamthang.launcher.domain.model.theme


/** Một icon trong bộ của theme [themeId] mà người dùng có thể chọn cho một app bất kỳ. */
data class IconChoice(
    val themeId: String,
    val version: Int,
    val slot: IconSlot,
    val url: String,
)

/** Các loại icon dùng được cho loại này, hợp nhất đứng trước: theme thường chỉ có icon Mail chung cho Gmail. */
fun IconSlot.withFallback(): List<IconSlot> =
    if (this == IconSlot.GMAIL) listOf(IconSlot.GMAIL, IconSlot.MAIL) else listOf(this)
