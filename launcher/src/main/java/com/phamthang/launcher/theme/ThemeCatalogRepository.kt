package com.phamthang.launcher.theme

/** Read-only catalog of curated themes, icon packs, wallpapers, and widgets. */
interface ThemeCatalogRepository {
    suspend fun getThemes(): Result<List<ThemeItem>>
    suspend fun getIconPacks(): Result<List<IconPackItem>>
    suspend fun getWallpapers(): Result<List<WallpaperItem>>
    suspend fun getWidgets(): Result<List<WidgetCatalogItem>>

    suspend fun getThemeById(id: String): Result<ThemeItem?>
    suspend fun getIconPackById(id: String): Result<IconPackItem?>
    suspend fun getWallpaperById(id: String): Result<WallpaperItem?>
    suspend fun getWidgetById(id: String): Result<WidgetCatalogItem?>

    /** Canonical asset path for a given [packId] and [slot]. */
    fun getIconSlotAsset(packId: String, slot: IconSlot): String
}
