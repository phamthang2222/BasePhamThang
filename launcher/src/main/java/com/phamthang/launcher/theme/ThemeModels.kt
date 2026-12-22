package com.phamthang.launcher.theme

import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.model.WidgetSize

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
    HOME("home", "Home");

    companion object {
        fun fromSlotId(id: String): IconSlot? = entries.firstOrNull { it.slotId == id }
    }
}

/** Category filter definitions for Themes, Wallpapers, Icons, and Widgets. */
enum class ThemeCategory(val id: String, val label: String) {
    ALL("all", "All"),
    ABSTRACT("abstract", "Abstract"),
    NATURE("nature", "Nature"),
    MINIMAL("minimal", "Minimal"),
    COLORFUL("colorful", "Colorful"),
    PASTEL("pastel", "Pastel"),
    DARK("dark", "Dark"),
    CLOCK("clock", "Clock"),
    WEATHER("weather", "Weather"),
    CALENDAR("calendar", "Calendar");

    companion object {
        val THEME_CATEGORIES: List<ThemeCategory> = listOf(ALL, ABSTRACT, NATURE, MINIMAL)
        val WALLPAPER_CATEGORIES: List<ThemeCategory> = listOf(ALL, ABSTRACT, NATURE, MINIMAL)
        val ICON_CATEGORIES: List<ThemeCategory> = listOf(ALL, COLORFUL, PASTEL, DARK, MINIMAL)
        val WIDGET_CATEGORIES: List<ThemeCategory> = listOf(ALL, CLOCK, WEATHER, CALENDAR)

        fun fromId(id: String): ThemeCategory? = entries.firstOrNull { it.id == id }
    }
}

/** A complete curated theme bundle referencing an icon pack, wallpaper, and recommended widgets. */
data class ThemeItem(
    val id: String,
    val name: String,
    val categoryId: String,
    val previewAssetPath: String,
    val iconPackId: String,
    val wallpaperId: String,
    val widgetIds: List<String>,
)

/** A themed icon pack mapping canonical [IconSlot] entries to asset paths. */
data class IconPackItem(
    val id: String,
    val name: String,
    val categoryId: String,
    val previewAssetPath: String,
    val iconAssets: Map<IconSlot, String>,
)

/** A wallpaper item backed by an asset path. */
data class WallpaperItem(
    val id: String,
    val name: String,
    val categoryId: String,
    val assetPath: String,
)

/** A widget catalog entry representing a kind and size combination. */
data class WidgetCatalogItem(
    val id: String,
    val name: String,
    val categoryId: String,
    val kind: WidgetKind,
    val size: WidgetSize,
    val previewAssetPath: String,
)

/** Persisted state of the currently applied theme customizations. */
data class AppliedThemeState(
    val activeThemeId: String? = null,
    val activeIconPackId: String? = null,
    val activeWallpaperId: String? = null,
    val revision: Long = 0L,
)
