package com.phamthang.launcher

import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.domain.model.home.PageTransition
import org.junit.Assert.assertEquals
import org.junit.Test

class PageTransitionTest {

    @Test
    fun entries_matchFourUnifiedFigmaTransitions() {
        assertEquals(
            listOf(
                PageTransition.DEFAULT,
                PageTransition.FLIP,
                PageTransition.ZOOM_IN,
                PageTransition.FADE,
            ),
            PageTransition.entries,
        )
        assertEquals(PageTransition.DEFAULT, PageTransition.INITIAL)
        assertEquals(PageTransition.DEFAULT, LauncherSettings().transition)
    }

    @Test
    fun fromId_supportsCurrentAndLegacyIds() {
        assertEquals(PageTransition.DEFAULT, PageTransition.fromId("DEFAULT"))
        assertEquals(PageTransition.DEFAULT, PageTransition.fromId("SLIDE"))

        assertEquals(PageTransition.FLIP, PageTransition.fromId("FLIP"))
        assertEquals(PageTransition.FLIP, PageTransition.fromId("CUBE"))

        assertEquals(PageTransition.ZOOM_IN, PageTransition.fromId("ZOOM_IN"))
        assertEquals(PageTransition.ZOOM_IN, PageTransition.fromId("ZOOM"))

        assertEquals(PageTransition.FADE, PageTransition.fromId("FADE"))
        assertEquals(PageTransition.FADE, PageTransition.fromId("DEPTH"))
        assertEquals(PageTransition.FADE, PageTransition.fromId("STACK"))
    }

    @Test
    fun fromId_unknownOrNullFallsBackToDefault() {
        assertEquals(PageTransition.DEFAULT, PageTransition.fromId(null))
        assertEquals(PageTransition.DEFAULT, PageTransition.fromId(""))
        assertEquals(PageTransition.DEFAULT, PageTransition.fromId("UNKNOWN"))
        assertEquals(PageTransition.DEFAULT, PageTransition.fromId("slide"))
    }
}
