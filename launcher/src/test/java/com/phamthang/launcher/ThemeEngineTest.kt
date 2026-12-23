package com.phamthang.launcher

import com.phamthang.launcher.model.GridItem
import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.model.WidgetSize
import com.phamthang.launcher.theme.IconPackAppMatcher
import com.phamthang.launcher.theme.IconSlot
import com.phamthang.launcher.theme.ThemeCatalogRepositoryImpl
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeEngineTest {

    private val catalog = ThemeCatalogRepositoryImpl()

    @Test
    fun iconPackAppMatcher_matchesCuratedPackages() {
        assertEquals(IconSlot.GMAIL, IconPackAppMatcher.match("com.google.android.gm"))
        assertEquals(IconSlot.YOUTUBE, IconPackAppMatcher.match("com.google.android.youtube"))
        assertEquals(IconSlot.INSTAGRAM, IconPackAppMatcher.match("com.instagram.android"))
        assertEquals(IconSlot.CHROME, IconPackAppMatcher.match("com.android.chrome"))
        assertEquals(IconSlot.MAPS, IconPackAppMatcher.match("com.google.android.apps.maps"))
        assertEquals(IconSlot.PHOTOS, IconPackAppMatcher.match("com.google.android.apps.photos"))
        assertEquals(IconSlot.PLAY_STORE, IconPackAppMatcher.match("com.android.vending"))
        assertEquals(IconSlot.CALENDAR, IconPackAppMatcher.match("com.google.android.calendar"))
        assertEquals(IconSlot.SETTINGS, IconPackAppMatcher.match("com.android.settings"))
        assertEquals(IconSlot.PHONE, IconPackAppMatcher.match("com.google.android.dialer"))
        assertEquals(IconSlot.MESSAGES, IconPackAppMatcher.match("com.google.android.apps.messaging"))
        assertEquals(IconSlot.FILES, IconPackAppMatcher.match("com.google.android.apps.nbu.files"))
    }

    @Test
    fun iconPackAppMatcher_fallsBackToIntentMatches_andReturnsNullWhenUnmatched() {
        val intentMatches = mapOf(
            "com.oem.custom.dialer" to IconSlot.PHONE,
            "com.google.android.gm" to IconSlot.MAIL,
        )
        // Curated table takes precedence over intent fallback.
        assertEquals(IconSlot.GMAIL, IconPackAppMatcher.match("com.google.android.gm", intentMatches))
        // Fallback resolves unknown OEM package.
        assertEquals(IconSlot.PHONE, IconPackAppMatcher.match("com.oem.custom.dialer", intentMatches))
        // Unmatched app returns null.
        assertNull(IconPackAppMatcher.match("com.example.random.game", intentMatches))
    }

    @Test
    fun widgetSize_spansAndOfSpan_supportSmallMediumAndLarge() {
        val grid4x6 = GridSize(4, 6)
        val grid5x7 = GridSize(5, 7)

        assertEquals(2, WidgetSize.SMALL.spanX(grid4x6))
        assertEquals(2, WidgetSize.SMALL.spanY())

        assertEquals(4, WidgetSize.MEDIUM.spanX(grid4x6))
        assertEquals(5, WidgetSize.MEDIUM.spanX(grid5x7))
        assertEquals(2, WidgetSize.MEDIUM.spanY())

        assertEquals(4, WidgetSize.LARGE.spanX(grid4x6))
        assertEquals(5, WidgetSize.LARGE.spanX(grid5x7))
        assertEquals(4, WidgetSize.LARGE.spanY())

        assertEquals(WidgetSize.SMALL, WidgetSize.ofSpan(2, 2))
        assertEquals(WidgetSize.MEDIUM, WidgetSize.ofSpan(4, 2))
        assertEquals(WidgetSize.LARGE, WidgetSize.ofSpan(4, 4))
        assertEquals(WidgetSize.LARGE, WidgetSize.of(GridItem("widget:weather:1", 0, 0, 4, 4)))
        assertEquals(WidgetSize.MEDIUM, WidgetSize.of(GridItem("widget:weather:2", 0, 0, 4, 2)))
        assertEquals(WidgetSize.SMALL, WidgetSize.of(GridItem("widget:clock:3", 0, 0, 2, 2)))
    }

    @Test
    fun themeCatalog_containsCanonicalThemesPacksWallpapersAndWidgets() = runBlocking {
        val themes = catalog.getThemes().getOrThrow()
        val packs = catalog.getIconPacks().getOrThrow()
        val wallpapers = catalog.getWallpapers().getOrThrow()
        val widgets = catalog.getWidgets().getOrThrow()

        assertEquals(4, themes.size)
        assertEquals(4, packs.size)
        assertEquals(4, wallpapers.size)
        assertEquals(12, widgets.size)
        assertEquals(24, IconSlot.entries.size)

        val expectedThemeIds = listOf("azure_tide", "violet_orbit", "jade_peaks", "solar_dunes")
        assertEquals(expectedThemeIds, themes.map { it.id })
        themes.forEach { theme ->
            assertEquals("theme/previews/theme_${theme.id}.png", theme.previewAssetPath)
            assertTrue(packs.any { it.id == theme.iconPackId })
            assertTrue(wallpapers.any { it.id == theme.wallpaperId })
            theme.widgetIds.forEach { widgetId ->
                assertTrue("Missing widget $widgetId", widgets.any { it.id == widgetId })
            }
        }

        wallpapers.forEach { wp ->
            assertEquals("theme/wallpapers/${wp.id}.png", wp.assetPath)
        }

        val expectedPackIds = listOf("pack_01", "pack_02", "pack_03", "pack_04")
        assertEquals(expectedPackIds, packs.map { it.id })
        packs.forEach { pack ->
            assertEquals(24, pack.iconAssets.size)
            IconSlot.entries.forEach { slot ->
                val expectedPath = "theme/icons/${pack.id}/${slot.slotId}.png"
                assertEquals(expectedPath, pack.iconAssets[slot])
                assertEquals(expectedPath, catalog.getIconSlotAsset(pack.id, slot))
            }
        }

        val expectedWidgetKinds = setOf(
            WidgetKind.CLOCK,
            WidgetKind.ANALOG_CLOCK,
            WidgetKind.WEATHER,
            WidgetKind.CALENDAR,
        )
        assertEquals(expectedWidgetKinds, widgets.map { it.kind }.toSet())
        assertEquals(WidgetSize.entries.toSet(), widgets.map { it.size }.toSet())
        widgets.forEach { widget ->
            val kindPrefix = when (widget.kind) {
                WidgetKind.CLOCK -> "clock"
                WidgetKind.ANALOG_CLOCK -> "analog"
                WidgetKind.WEATHER -> "weather"
                WidgetKind.CALENDAR -> "calendar"
                WidgetKind.BATTERY -> "battery"
                WidgetKind.PHOTO -> "photo"
                WidgetKind.APP_SUGGESTIONS -> "app_suggestions"
            }
            val sizeSuffix = widget.size.name.lowercase()
            assertEquals("theme/widgets/widget_${kindPrefix}_${sizeSuffix}.png", widget.previewAssetPath)
        }
    }
}
