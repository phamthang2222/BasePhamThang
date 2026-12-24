package com.phamthang.launcher.theme

import com.phamthang.launcher.model.HomeWidget
import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.theme.server.WidgetColors

/** Canonical icon slots supported by launcher icon packs. */
enum class IconSlot(val slotId: String, val displayName: String) {
    PHONE("phone", "Phone"),
    MAIL("mail", "Mail"),
    PHOTOS("photos", "Photos"),
    MESSAGES("messages", "Messages"),
    MUSIC("music", "Music"),
    MAPS("maps", "Maps"),
    CLOCK("clock", "Clock"),
    CAMERA("camera", "Camera"),
    SETTINGS("settings", "Settings"),
    FACETIME("facetime", "FaceTime"),
    NOTES("notes", "Notes"),
    REMINDERS("reminders", "Reminders"),
    FILES("files", "Files"),
    PLAY_STORE("play_store", "Play Store"),
    WALLET("wallet", "Wallet"),
    HEALTH("health", "Health"),
    YOUTUBE("youtube", "YouTube"),
    INSTAGRAM("instagram", "Instagram"),
    CHROME("chrome", "Chrome"),
    CALENDAR("calendar", "Calendar"),
    WEATHER("weather", "Weather"),
    CONTACTS("contacts", "Contacts"),
    GMAIL("gmail", "Gmail"),
    HOME("home", "Home"),
    CALCULATOR("calculator", "Calculator");

    companion object {
        fun fromSlotId(id: String): IconSlot? = entries.firstOrNull { it.slotId == id }
    }
}

/** Persisted state of the currently applied theme customizations. */
data class AppliedThemeState(
    val activeThemeId: String? = null,
    val activeIconPackId: String? = null,
    val activeWallpaperId: String? = null,
    /** Phiên bản của bộ icon đang dùng, để biết đọc ảnh đã tải ở thư mục nào. */
    val activeIconPackVersion: Int = 0,
    /** Theme của từng widget trên Home, theo key; widget không có trong map thì dùng giao diện gốc. */
    val widgetThemes: Map<String, WidgetThemeRef> = emptyMap(),
    /** Theme sẽ dùng cho widget thêm vào Home sau này. */
    val newWidgetThemes: NewWidgetThemes = NewWidgetThemes(),
    val revision: Long = 0L,
)

/** Bộ widget của theme mà một widget trên Home đang dùng. Màu được lưu kèm để vẽ được khi không có mạng. */
data class WidgetThemeRef(val themeId: String, val version: Int, val colors: WidgetColors)

/**
 * Theme cho widget thêm sau này: loại đã được Apply riêng thì theo [byKind], loại khác theo [fallback]
 * (theme Apply gần nhất). Cả hai đều không có thì widget mới dùng giao diện gốc.
 */
data class NewWidgetThemes(
    val byKind: Map<WidgetKind, WidgetThemeRef> = emptyMap(),
    val fallback: WidgetThemeRef? = null,
) {
    /** Theme cho widget mới có key [widgetKey]. Theme không có ảnh cho loại đó thì widget vẫn vẽ giao diện gốc. */
    fun themeFor(widgetKey: String): WidgetThemeRef? = HomeWidget.parse(widgetKey)?.let { byKind[it.kind] ?: fallback }
}
