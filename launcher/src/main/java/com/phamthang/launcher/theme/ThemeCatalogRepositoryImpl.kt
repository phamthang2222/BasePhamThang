package com.phamthang.launcher.theme

import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.model.WidgetSize
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline-first local catalog of themes, icon packs, wallpapers, and widgets.
 * Return types are wrapped in [Result] so a remote API data source can drop in later.
 */
@Singleton
class ThemeCatalogRepositoryImpl @Inject constructor() : ThemeCatalogRepository {

    private val wallpapers: List<WallpaperItem> = listOf(
        WallpaperItem(
            id = THEME_AZURE_TIDE,
            name = "Azure Tide",
            categoryId = ThemeCategory.ABSTRACT.id,
            assetPath = wallpaperAsset(THEME_AZURE_TIDE),
        ),
        WallpaperItem(
            id = THEME_VIOLET_ORBIT,
            name = "Violet Orbit",
            categoryId = ThemeCategory.ABSTRACT.id,
            assetPath = wallpaperAsset(THEME_VIOLET_ORBIT),
        ),
        WallpaperItem(
            id = THEME_JADE_PEAKS,
            name = "Jade Peaks",
            categoryId = ThemeCategory.NATURE.id,
            assetPath = wallpaperAsset(THEME_JADE_PEAKS),
        ),
        WallpaperItem(
            id = THEME_SOLAR_DUNES,
            name = "Solar Dunes",
            categoryId = ThemeCategory.MINIMAL.id,
            assetPath = wallpaperAsset(THEME_SOLAR_DUNES),
        ),
    )

    private val iconPacks: List<IconPackItem> = listOf(
        buildIconPack(PACK_01, "Original", ThemeCategory.COLORFUL, IconSlot.PHONE),
        buildIconPack(PACK_02, "Pastel", ThemeCategory.PASTEL, IconSlot.PHOTOS),
        buildIconPack(PACK_03, "Dark", ThemeCategory.DARK, IconSlot.SETTINGS),
        buildIconPack(PACK_04, "Minimal", ThemeCategory.MINIMAL, IconSlot.CLOCK),
    )

    private val widgets: List<WidgetCatalogItem> = buildWidgets()

    private val themes: List<ThemeItem> = listOf(
        ThemeItem(
            id = THEME_AZURE_TIDE,
            name = "Azure Tide",
            categoryId = ThemeCategory.ABSTRACT.id,
            previewAssetPath = themePreviewAsset(THEME_AZURE_TIDE),
            iconPackId = PACK_01,
            wallpaperId = THEME_AZURE_TIDE,
            widgetIds = listOf("clock_small", "weather_medium", "calendar_large"),
        ),
        ThemeItem(
            id = THEME_VIOLET_ORBIT,
            name = "Violet Orbit",
            categoryId = ThemeCategory.ABSTRACT.id,
            previewAssetPath = themePreviewAsset(THEME_VIOLET_ORBIT),
            iconPackId = PACK_02,
            wallpaperId = THEME_VIOLET_ORBIT,
            widgetIds = listOf("analog_small", "weather_medium", "clock_large"),
        ),
        ThemeItem(
            id = THEME_JADE_PEAKS,
            name = "Jade Peaks",
            categoryId = ThemeCategory.NATURE.id,
            previewAssetPath = themePreviewAsset(THEME_JADE_PEAKS),
            iconPackId = PACK_03,
            wallpaperId = THEME_JADE_PEAKS,
            widgetIds = listOf("weather_small", "calendar_medium", "analog_large"),
        ),
        ThemeItem(
            id = THEME_SOLAR_DUNES,
            name = "Solar Dunes",
            categoryId = ThemeCategory.MINIMAL.id,
            previewAssetPath = themePreviewAsset(THEME_SOLAR_DUNES),
            iconPackId = PACK_04,
            wallpaperId = THEME_SOLAR_DUNES,
            widgetIds = listOf("calendar_small", "clock_medium", "weather_large"),
        ),
    )

    override suspend fun getThemes(): Result<List<ThemeItem>> = Result.success(themes)

    override suspend fun getIconPacks(): Result<List<IconPackItem>> = Result.success(iconPacks)

    override suspend fun getWallpapers(): Result<List<WallpaperItem>> = Result.success(wallpapers)

    override suspend fun getWidgets(): Result<List<WidgetCatalogItem>> = Result.success(widgets)

    override suspend fun getThemeById(id: String): Result<ThemeItem?> =
        Result.success(themes.firstOrNull { it.id == id })

    override suspend fun getIconPackById(id: String): Result<IconPackItem?> =
        Result.success(iconPacks.firstOrNull { it.id == id })

    override suspend fun getWallpaperById(id: String): Result<WallpaperItem?> =
        Result.success(wallpapers.firstOrNull { it.id == id })

    override suspend fun getWidgetById(id: String): Result<WidgetCatalogItem?> =
        Result.success(widgets.firstOrNull { it.id == id })

    override fun getIconSlotAsset(packId: String, slot: IconSlot): String =
        "$ICONS_DIR/$packId/${slot.slotId}.png"

    private fun buildIconPack(
        id: String,
        name: String,
        category: ThemeCategory,
        previewSlot: IconSlot,
    ): IconPackItem {
        val assets = IconSlot.entries.associateWith { slot -> getIconSlotAsset(id, slot) }
        return IconPackItem(
            id = id,
            name = name,
            categoryId = category.id,
            previewAssetPath = getIconSlotAsset(id, previewSlot),
            iconAssets = assets,
        )
    }

    private fun buildWidgets(): List<WidgetCatalogItem> {
        val specs = listOf(
            WidgetSpec(WidgetKind.CLOCK, "clock", "Clock", ThemeCategory.CLOCK),
            WidgetSpec(WidgetKind.ANALOG_CLOCK, "analog", "Analog Clock", ThemeCategory.CLOCK),
            WidgetSpec(WidgetKind.WEATHER, "weather", "Weather", ThemeCategory.WEATHER),
            WidgetSpec(WidgetKind.CALENDAR, "calendar", "Calendar", ThemeCategory.CALENDAR),
        )
        val sizes = listOf(
            WidgetSizeSpec(WidgetSize.SMALL, "small", "Small"),
            WidgetSizeSpec(WidgetSize.MEDIUM, "medium", "Medium"),
            WidgetSizeSpec(WidgetSize.LARGE, "large", "Large"),
        )
        return specs.flatMap { spec ->
            sizes.map { sizeSpec ->
                WidgetCatalogItem(
                    id = "${spec.prefix}_${sizeSpec.suffix}",
                    name = "${spec.label} (${sizeSpec.label})",
                    categoryId = spec.category.id,
                    kind = spec.kind,
                    size = sizeSpec.size,
                    previewAssetPath = "$WIDGETS_DIR/widget_${spec.prefix}_${sizeSpec.suffix}.png",
                )
            }
        }
    }

    private data class WidgetSpec(
        val kind: WidgetKind,
        val prefix: String,
        val label: String,
        val category: ThemeCategory,
    )

    private data class WidgetSizeSpec(
        val size: WidgetSize,
        val suffix: String,
        val label: String,
    )

    companion object {
        const val THEME_AZURE_TIDE = "azure_tide"
        const val THEME_VIOLET_ORBIT = "violet_orbit"
        const val THEME_JADE_PEAKS = "jade_peaks"
        const val THEME_SOLAR_DUNES = "solar_dunes"

        const val PACK_01 = "pack_01"
        const val PACK_02 = "pack_02"
        const val PACK_03 = "pack_03"
        const val PACK_04 = "pack_04"

        private const val ICONS_DIR = "theme/icons"
        private const val WALLPAPERS_DIR = "theme/wallpapers"
        private const val PREVIEWS_DIR = "theme/previews"
        private const val WIDGETS_DIR = "theme/widgets"

        fun wallpaperAsset(id: String): String = "$WALLPAPERS_DIR/$id.png"
        fun themePreviewAsset(id: String): String = "$PREVIEWS_DIR/theme_$id.png"
    }
}
