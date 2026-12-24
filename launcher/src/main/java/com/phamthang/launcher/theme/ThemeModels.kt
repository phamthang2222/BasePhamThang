package com.phamthang.launcher.theme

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
    val revision: Long = 0L,
)

/** Bộ widget của theme mà một widget trên Home đang dùng. Màu được lưu kèm để vẽ được khi không có mạng. */
data class WidgetThemeRef(val themeId: String, val version: Int, val colors: WidgetColors)
