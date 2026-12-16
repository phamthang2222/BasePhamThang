package com.phamthang.launcher

import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.model.HomeLayout.Companion.PAGE_SIZE
import com.phamthang.launcher.utils.HomeLayoutReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutReducerTest {

    private fun keys(count: Int, prefix: String = "app") = (1..count).map { "$prefix$it" }

    @Test
    fun createDefault_putsPreferredAppsInDock_andPaginatesTheRest() {
        val apps = keys(30)
        val layout = HomeLayoutReducer.createDefault(apps, listOf("app5", "missing", "app1"))

        assertEquals(listOf("app5", "app1"), layout.dock)
        assertEquals(2, layout.pages.size)
        assertEquals(PAGE_SIZE, layout.pages[0].size)
        assertEquals(28, layout.pages.flatten().size)
    }

    @Test
    fun reconcile_removesUninstalledApps_andAppendsNewAppsToLastPage() {
        val layout = HomeLayout(pages = listOf(listOf("a", "b", "c")), dock = listOf("d"))
        val result = HomeLayoutReducer.reconcile(layout, listOf("a", "c", "d", "e"))

        assertEquals(listOf(listOf("a", "c", "e")), result.pages)
        assertEquals(listOf("d"), result.dock)
    }

    @Test
    fun reconcile_keepsLibraryOnlyAppsOffTheHomeScreen() {
        val layout = HomeLayout(pages = listOf(listOf("a")), libraryOnly = setOf("b"))
        val result = HomeLayoutReducer.reconcile(layout, listOf("a", "b"))

        assertEquals(listOf(listOf("a")), result.pages)
        assertEquals(setOf("b"), result.libraryOnly)
    }

    @Test
    fun replacePageOrder_ignoresOrderWithDifferentApps() {
        val layout = HomeLayout(pages = listOf(listOf("a", "b")))

        assertEquals(listOf("b", "a"), HomeLayoutReducer.replacePageOrder(layout, 0, listOf("b", "a")).pages[0])
        assertEquals(layout, HomeLayoutReducer.replacePageOrder(layout, 0, listOf("a", "x")))
    }

    @Test
    fun moveToPage_cascadesOverflowToNextPage() {
        val full = keys(PAGE_SIZE, "p")
        val layout = HomeLayout(pages = listOf(full, listOf("x")))
        val result = HomeLayoutReducer.moveToPage(layout, "x", 0)

        assertEquals(PAGE_SIZE, result.pages[0].size)
        assertEquals("x", result.pages[0].last())
        assertEquals(listOf("p$PAGE_SIZE"), result.pages[1])
    }

    @Test
    fun moveToPage_canCreateNewPage_andRemovesEmptyPage() {
        val layout = HomeLayout(pages = listOf(listOf("a", "b")))
        val result = HomeLayoutReducer.moveToPage(layout, "b", 1)
        assertEquals(listOf(listOf("a"), listOf("b")), result.pages)

        val back = HomeLayoutReducer.moveToPage(result, "b", 0)
        assertEquals(listOf(listOf("a", "b")), back.pages)
    }

    @Test
    fun addToDock_returnsNullWhenFull() {
        val layout = HomeLayout(pages = listOf(listOf("e")), dock = listOf("a", "b", "c", "d"))
        assertNull(HomeLayoutReducer.addToDock(layout, "e"))
    }

    @Test
    fun dockRoundTrip_movesAppBetweenPageAndDock() {
        val layout = HomeLayout(pages = listOf(listOf("a", "b")))
        val docked = HomeLayoutReducer.addToDock(layout, "a")
        assertEquals(listOf("a"), docked?.dock)
        assertEquals(listOf(listOf("b")), docked?.pages)

        val undocked = HomeLayoutReducer.removeFromDock(requireNotNull(docked), "a")
        assertTrue(undocked.dock.isEmpty())
        assertEquals(listOf(listOf("b", "a")), undocked.pages)
    }

    @Test
    fun removeFromHome_thenAddToHome_restoresApp() {
        val layout = HomeLayout(pages = listOf(listOf("a", "b")))
        val removed = HomeLayoutReducer.removeFromHome(layout, "a")
        assertEquals(listOf(listOf("b")), removed.pages)
        assertEquals(setOf("a"), removed.libraryOnly)

        val restored = HomeLayoutReducer.addToHome(removed, "a")
        assertEquals(listOf(listOf("b", "a")), restored.pages)
        assertTrue(restored.libraryOnly.isEmpty())
    }
}
