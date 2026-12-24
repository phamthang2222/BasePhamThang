package com.phamthang.launcher

import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.platform.icon.IconPackAppMatcher
import com.phamthang.launcher.domain.model.theme.IconSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThemeEngineTest {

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
        assertEquals(IconSlot.CALCULATOR, IconPackAppMatcher.match("com.google.android.calculator"))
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
}
