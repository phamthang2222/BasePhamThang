package com.phamthang.launcher

import com.phamthang.launcher.domain.model.home.DropTarget
import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeLayout.Companion.COLUMNS
import com.phamthang.launcher.domain.model.home.HomeLayout.Companion.DOCK_SIZE
import com.phamthang.launcher.domain.model.home.HomeLayout.Companion.PAGE_SIZE
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.logic.HomeLayoutReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutReducerTest {

    private fun keys(count: Int, prefix: String = "app") = (0 until count).map { "$prefix$it" }

    private fun HomeLayout.cellOf(key: String): Pair<Int, Int>? = findItem(key)?.let { it.x to it.y }

    /** Mọi trang không có ô chồng nhau và mọi ô nằm trong lưới. */
    private fun assertValid(layout: HomeLayout) {
        layout.pages.forEach { page ->
            page.forEach { item ->
                assertTrue(item.x in 0 until COLUMNS && item.y in 0 until HomeLayout.ROWS)
                assertEquals(1, page.count { it.overlaps(item) })
            }
        }
        val all = layout.pages.flatten().map { it.key } + layout.dock
        assertEquals(all.size, all.toSet().size)
    }

    @Test
    fun createDefault_putsPreferredAppsInDockAndFillsGridInReadingOrder() {
        val all = keys(30)
        val layout = HomeLayoutReducer.createDefault(all, listOf("app3", "app1", "missing"))

        assertEquals(listOf("app3", "app1"), layout.dock)
        assertEquals(2, layout.pages.size)
        assertEquals(PAGE_SIZE, layout.pages[0].size)
        assertEquals(0 to 0, layout.cellOf("app0"))
        assertEquals(1 to 0, layout.cellOf("app2"))
        assertEquals(0 to 1, layout.cellOf("app6"))
        assertValid(layout)
    }

    @Test
    fun createDefault_limitsDockSize() {
        val all = keys(10)
        val layout = HomeLayoutReducer.createDefault(all, all.take(6))
        assertEquals(DOCK_SIZE, layout.dock.size)
    }

    @Test
    fun moveItem_toEmptyCell_leavesGapBehind() {
        val layout = HomeLayoutReducer.createDefault(keys(5), emptyList())
        val result = HomeLayoutReducer.moveItem(layout, "app0", DropTarget.Page(0, 3, 4))!!

        assertEquals(3 to 4, result.cellOf("app0"))
        assertEquals(1 to 0, result.cellOf("app1"))
        assertTrue(result.pages[0].none { it.x == 0 && it.y == 0 })
        assertValid(result)
    }

    @Test
    fun moveItem_toOccupiedCell_shiftsChainUntilFirstGap() {
        // app0..app5 ở hàng 0 và hàng 1; ô (2,1) trở đi trống.
        val layout = HomeLayoutReducer.createDefault(keys(6), emptyList())
        val result = HomeLayoutReducer.moveItem(layout, "app5", DropTarget.Page(0, 1, 0))!!

        assertEquals(1 to 0, result.cellOf("app5"))
        assertEquals(2 to 0, result.cellOf("app1"))
        assertEquals(3 to 0, result.cellOf("app2"))
        assertEquals(0 to 1, result.cellOf("app3"))
        assertEquals(1 to 1, result.cellOf("app4"))
        assertValid(result)
    }

    @Test
    fun moveItem_onFullPage_pushesLastAppToStartOfNextPage() {
        val layout = HomeLayoutReducer.createDefault(keys(PAGE_SIZE + 2), emptyList())
        val result = HomeLayoutReducer.moveItem(layout, "app24", DropTarget.Page(0, 0, 0))!!

        assertEquals(0, result.pageIndexOf("app24"))
        assertEquals(0 to 0, result.cellOf("app24"))
        assertEquals(1, result.pageIndexOf("app23"))
        assertEquals(0 to 0, result.cellOf("app23"))
        assertEquals(1 to 0, result.cellOf("app25"))
        assertValid(result)
    }

    @Test
    fun moveItem_toNewPage_createsPageAndDropsEmptySourcePage() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem("a", 0, 0)), listOf(GridItem("b", 0, 0))))
        val result = HomeLayoutReducer.moveItem(layout, "a", DropTarget.Page(2, 1, 1))!!

        assertEquals(2, result.pages.size)
        assertEquals(1, result.pageIndexOf("a"))
        assertEquals(1 to 1, result.cellOf("a"))
    }

    @Test
    fun moveItem_previewKeepsEmptyPagesSoIndexesStayStable() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem("a", 0, 0)), listOf(GridItem("b", 0, 0))))
        val preview = HomeLayoutReducer.moveItem(layout, "a", DropTarget.Page(1, 1, 0), dropEmptyPages = false)!!

        assertEquals(2, preview.pages.size)
        assertTrue(preview.pages[0].isEmpty())
        assertEquals(1, preview.pageIndexOf("a"))
    }

    @Test
    fun moveItem_pageToDock_insertsAtIndex() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem("a", 0, 0))), dock = listOf("d1", "d2"))
        val result = HomeLayoutReducer.moveItem(layout, "a", DropTarget.Dock(1))!!

        assertEquals(listOf("d1", "a", "d2"), result.dock)
        assertEquals(-1, result.pageIndexOf("a"))
        assertEquals(1, result.pages.size)
    }

    @Test
    fun moveItem_toFullDock_isRejected() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem("a", 0, 0))), dock = keys(DOCK_SIZE, "d"))
        assertNull(HomeLayoutReducer.moveItem(layout, "a", DropTarget.Dock(0)))
    }

    @Test
    fun moveItem_reorderWithinFullDock_isAllowed() {
        val layout = HomeLayout(dock = listOf("d0", "d1", "d2", "d3"))
        val result = HomeLayoutReducer.moveItem(layout, "d0", DropTarget.Dock(3))!!
        assertEquals(listOf("d1", "d2", "d3", "d0"), result.dock)
    }

    @Test
    fun moveItem_dockToPage_freesDockSlot() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem("a", 0, 0))), dock = listOf("d0", "d1"))
        val result = HomeLayoutReducer.moveItem(layout, "d0", DropTarget.Page(0, 0, 0))!!

        assertEquals(listOf("d1"), result.dock)
        assertEquals(0 to 0, result.cellOf("d0"))
        assertEquals(1 to 0, result.cellOf("a"))
    }

    @Test
    fun moveItem_singleAppSkipsOverWidget() {
        val widget = GridItem("w", 0, 1, spanX = 2, spanY = 2)
        val layout = HomeLayout(
            pages = listOf(listOf(GridItem("a", 0, 0), GridItem("b", 1, 0), GridItem("c", 2, 0), GridItem("d", 3, 0), widget)),
        )
        val result = HomeLayoutReducer.moveItem(layout, "x", DropTarget.Page(0, 2, 0))!!

        assertEquals(2 to 0, result.cellOf("x"))
        assertEquals(3 to 0, result.cellOf("c"))
        assertEquals(2 to 1, result.cellOf("d"))
        assertEquals(0 to 1, result.cellOf("w"))
        assertValid(result)
    }

    @Test
    fun moveToPage_usesFirstFreeCellOfTargetPage() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem("a", 0, 0), GridItem("b", 1, 0)), listOf(GridItem("c", 0, 0))))
        val result = HomeLayoutReducer.moveToPage(layout, "a", 1)

        assertEquals(1, result.pageIndexOf("a"))
        assertEquals(1 to 0, result.cellOf("a"))
    }

    @Test
    fun reconcile_removesUninstalledKeepsGapsAndPlacesNewAppInFreeCell() {
        val layout = HomeLayout(
            pages = listOf(listOf(GridItem("a", 0, 0), GridItem("gone", 1, 0), GridItem("b", 3, 2))),
            dock = listOf("d", "goneDock"),
        )
        val result = HomeLayoutReducer.reconcile(layout, listOf("a", "b", "d", "new"))

        assertEquals(listOf("d"), result.dock)
        assertEquals(3 to 2, result.cellOf("b"))
        assertEquals(1 to 0, result.cellOf("new"))
        assertValid(result)
    }

    @Test
    fun reconcile_fixesOverlappingAndOutOfBoundsItems() {
        val layout = HomeLayout(
            pages = listOf(listOf(GridItem("a", 0, 0), GridItem("b", 0, 0), GridItem("c", 9, 9))),
        )
        val result = HomeLayoutReducer.reconcile(layout, listOf("a", "b", "c"))

        assertEquals(0 to 0, result.cellOf("a"))
        assertEquals(1 to 0, result.cellOf("b"))
        assertEquals(2 to 0, result.cellOf("c"))
        assertValid(result)
    }

    @Test
    fun reconcile_dropsPageEmptiedByUninstall() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem("a", 0, 0)), listOf(GridItem("gone", 0, 0))))
        val result = HomeLayoutReducer.reconcile(layout, listOf("a"))
        assertEquals(1, result.pages.size)
    }

    @Test
    fun removeFromHome_thenAddToHome_roundTrips() {
        val layout = HomeLayoutReducer.createDefault(keys(3), emptyList())
        val removed = HomeLayoutReducer.removeFromHome(layout, "app0")
        assertTrue("app0" in removed.libraryOnly)
        assertEquals(-1, removed.pageIndexOf("app0"))

        val added = HomeLayoutReducer.addToHome(removed, "app0")
        assertTrue("app0" !in added.libraryOnly)
        assertEquals(0 to 0, added.cellOf("app0"))
    }

    @Test
    fun addToDock_whenFull_returnsNull_andRemoveFromDock_placesOnPage() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem("a", 0, 0))), dock = keys(DOCK_SIZE, "d"))
        assertNull(HomeLayoutReducer.addToDock(layout, "a"))

        val result = HomeLayoutReducer.removeFromDock(layout, "d0")
        assertEquals(1 to 0, result.cellOf("d0"))
        assertEquals(DOCK_SIZE - 1, result.dock.size)
    }

    @Test
    fun addFirstIfMissing_takesFirstCellAndShiftsAppsUntilGap() {
        val page = listOf(GridItem("app0", 0, 0), GridItem("app1", 1, 0), GridItem("app2", 3, 0))
        val layout = HomeLayoutReducer.addFirstIfMissing(HomeLayout(pages = listOf(page)), "settings")

        assertEquals(0 to 0, layout.cellOf("settings"))
        assertEquals(1 to 0, layout.cellOf("app0"))
        assertEquals(2 to 0, layout.cellOf("app1"))
        assertEquals(3 to 0, layout.cellOf("app2"))
        assertValid(layout)
    }

    @Test
    fun addFirstIfMissing_goesAfterWidgetsAndPushesFullPageToNextPage() {
        val widgets = listOf(WidgetKind.WEATHER to WidgetSize.SMALL, WidgetKind.CALENDAR to WidgetSize.SMALL)
        val saved = HomeLayoutReducer.createDefault(keys(16), emptyList(), defaultWidgets = widgets)
        val layout = HomeLayoutReducer.addFirstIfMissing(saved, "settings")

        assertEquals(0 to 2, layout.cellOf("settings"))
        assertEquals(1 to 2, layout.cellOf("app0"))
        assertEquals(1, layout.pageIndexOf("app15"))
        assertValid(layout)
    }

    @Test
    fun addFirstIfMissing_keepsPlaceChosenByUser() {
        val moved = HomeLayout(pages = listOf(listOf(GridItem("app0", 0, 0), GridItem("settings", 2, 3))))
        val removed = HomeLayoutReducer.removeFromHome(moved, "settings")
        val docked = HomeLayout(pages = moved.pages.map { it.take(1) }, dock = listOf("settings"))

        listOf(moved, removed, docked).forEach { layout ->
            assertEquals(layout, HomeLayoutReducer.addFirstIfMissing(layout, "settings"))
        }
    }
}
