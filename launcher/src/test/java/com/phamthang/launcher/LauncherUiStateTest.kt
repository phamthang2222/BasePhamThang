package com.phamthang.launcher

import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.presentation.home.state.HomePage
import com.phamthang.launcher.presentation.home.state.LauncherUiState
import com.phamthang.launcher.presentation.home.state.PlacedApp
import com.phamthang.launcher.presentation.home.state.PlacedWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kiểm thử các thuộc tính dẫn xuất và cache lazy trên [LauncherUiState.Ready]. */
class LauncherUiStateTest {

    private val appA = app("com.a/Main", "Alpha")
    private val appB = app("com.b/Main", "Beta")
    private val appC = app("com.c/Main", "Gamma")
    private val appD = app("com.d/Main", "Delta")
    private val appsByKey = listOf(appA, appB, appC, appD).associateBy { it.key }

    private val clockKey = HomeWidget.createKey(WidgetKind.CLOCK, "c1")
    private val weatherKey = HomeWidget.createKey(WidgetKind.WEATHER, "w1")
    private val photoKey = HomeWidget.createKey(WidgetKind.PHOTO, "p1")

    @Test
    fun homePages_multiPageMixedItems_keepsOrderSeparatesAppsAndWidgetsAndDropsUninstalled() {
        val clockItem = GridItem(clockKey, 0, 0, 2, 2)
        val appAItem = GridItem(appA.key, 2, 0)
        val appBItem = GridItem(appB.key, 0, 2)
        val appCItem = GridItem(appC.key, 0, 0)
        val weatherItem = GridItem(weatherKey, 0, 1, 4, 2)
        val photoItem = GridItem(photoKey, 0, 4, 2, 2)

        val layout = HomeLayout(
            pages = listOf(
                listOf(
                    clockItem,
                    appAItem,
                    GridItem("gone.pkg/GoneActivity", 3, 0),
                    appBItem,
                    GridItem("widget:unknown_kind:u1", 1, 2, 2, 2),
                ),
                listOf(
                    appCItem,
                    weatherItem,
                    GridItem("removed.pkg/RemovedActivity", 1, 3),
                    photoItem,
                ),
            ),
        )
        val state = LauncherUiState.Ready(apps = appsByKey, sortedApps = listOf(appA, appB, appC, appD), layout = layout)

        val expected = listOf(
            HomePage(
                apps = listOf(PlacedApp(appAItem, appA), PlacedApp(appBItem, appB)),
                widgets = listOf(PlacedWidget(clockItem, HomeWidget(clockKey, WidgetKind.CLOCK))),
            ),
            HomePage(
                apps = listOf(PlacedApp(appCItem, appC)),
                widgets = listOf(
                    PlacedWidget(weatherItem, HomeWidget(weatherKey, WidgetKind.WEATHER)),
                    PlacedWidget(photoItem, HomeWidget(photoKey, WidgetKind.PHOTO)),
                ),
            ),
        )
        assertEquals(expected, state.homePages)
        assertEquals(expected.map { it.apps }, state.pages)
    }

    @Test
    fun pagesAndHomePages_repeatedReads_returnSameCachedListInstance() {
        val layout = HomeLayout(
            pages = listOf(
                listOf(GridItem(clockKey, 0, 0, 2, 2), GridItem(appA.key, 2, 0)),
                listOf(GridItem(appB.key, 0, 0)),
            ),
        )
        val state = LauncherUiState.Ready(apps = appsByKey, layout = layout)

        val pagesFirst = state.pages
        val pagesSecond = state.pages
        val homePagesFirst = state.homePages
        val homePagesSecond = state.homePages

        assertSame(pagesFirst, pagesSecond)
        assertSame(homePagesFirst, homePagesSecond)

        val updated = state.copy(badgeCounts = mapOf(appA.packageName to 3))
        assertEquals(pagesFirst, updated.pages)
        assertEquals(homePagesFirst, updated.homePages)
        assertSame(updated.pages, updated.pages)
        assertSame(updated.homePages, updated.homePages)
    }

    @Test
    fun dock_preservesOrderAndSkipsUninstalledApps() {
        val layout = HomeLayout(
            dock = listOf(appB.key, "uninstalled.pkg/Main", appA.key),
        )
        val state = LauncherUiState.Ready(apps = appsByKey, layout = layout)

        assertEquals(listOf(appB, appA), state.dock)
    }

    @Test
    fun selectedOnHome_excludesDockLibraryOnlyAndUninstalledKeys() {
        val layout = HomeLayout(
            pages = listOf(
                listOf(GridItem(appA.key, 0, 0), GridItem(clockKey, 0, 1, 2, 2)),
                listOf(GridItem(appB.key, 0, 0)),
            ),
            dock = listOf(appC.key),
            libraryOnly = setOf(appD.key),
        )
        val state = LauncherUiState.Ready(
            apps = appsByKey,
            layout = layout,
            isSelectMode = true,
            selectedKeys = setOf(appA.key, clockKey, appB.key, appC.key, appD.key, "missing.pkg/Main"),
        )

        assertEquals(setOf(appA.key, clockKey, appB.key), state.selectedOnHome)
    }

    @Test
    fun hasWidget_checksAllPagesByKind() {
        val layout = HomeLayout(
            pages = listOf(
                listOf(GridItem(clockKey, 0, 0, 2, 2), GridItem(appA.key, 2, 0)),
                listOf(GridItem(weatherKey, 0, 0, 4, 2), GridItem("widget:legacy:1", 0, 2, 2, 2)),
            ),
        )
        val state = LauncherUiState.Ready(apps = appsByKey, layout = layout)

        assertTrue(state.hasWidget(WidgetKind.CLOCK))
        assertTrue(state.hasWidget(WidgetKind.WEATHER))
        assertFalse(state.hasWidget(WidgetKind.CALENDAR))
        assertFalse(state.hasWidget(WidgetKind.PHOTO))
    }

    private fun app(key: String, label: String): LauncherApp {
        val pkg = key.substringBefore('/')
        val activity = key.substringAfter('/')
        return LauncherApp(key = key, packageName = pkg, activityName = activity, label = label, category = -1)
    }
}
