package com.phamthang.launcher

import com.phamthang.launcher.domain.model.home.DropTarget
import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.logic.HomeLayoutReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Đổi kích thước lưới và đặt widget trên trang Home. */
class GridWidgetReducerTest {

    private fun keys(count: Int, prefix: String = "app") = (0 until count).map { "$prefix$it" }

    private val clock = HomeWidget.createKey(WidgetKind.CLOCK, "c1")
    private val weather = HomeWidget.createKey(WidgetKind.WEATHER, "w1")

    /** Mọi ô nằm trong lưới của bố cục và không chồng nhau; không key nào bị lặp. */
    private fun assertValid(layout: HomeLayout) {
        val grid = layout.grid
        layout.pages.forEach { page ->
            page.forEach { item ->
                assertTrue("$item ngoài lưới ${grid.id}", item.x >= 0 && item.x + item.spanX <= grid.columns)
                assertTrue("$item ngoài lưới ${grid.id}", item.y >= 0 && item.y + item.spanY <= grid.rows)
                assertEquals(1, page.count { it.overlaps(item) })
            }
        }
        val all = layout.pages.flatten().map { it.key } + layout.dock
        assertEquals(all.size, all.toSet().size)
    }

    private fun HomeLayout.homeKeys(): List<String> = pages.flatten().map { it.key }

    @Test
    fun gridSize_parsesKnownIdsAndFallsBackToDefault() {
        assertEquals(GridSize(5, 7), GridSize.fromId("5x7"))
        assertEquals(GridSize.DEFAULT, GridSize.fromId("9x9"))
        assertEquals(GridSize.DEFAULT, GridSize.fromId(null))
    }

    @Test
    fun createDefault_usesGivenGrid() {
        val layout = HomeLayoutReducer.createDefault(keys(40), emptyList(), GridSize(5, 7))
        assertEquals(35, layout.pages[0].size)
        assertEquals(4 to 0, layout.findItem("app4")?.let { it.x to it.y })
        assertEquals(0 to 1, layout.findItem("app5")?.let { it.x to it.y })
        assertValid(layout)
    }

    @Test
    fun changeGrid_toLarger_packsAppsInReadingOrderWithoutLosingAny() {
        val layout = HomeLayoutReducer.createDefault(keys(30), emptyList())
        val result = HomeLayoutReducer.changeGrid(layout, GridSize(5, 7))

        assertEquals(GridSize(5, 7), result.grid)
        assertEquals(keys(30).toSet(), result.homeKeys().toSet())
        // Trang 1 giữ 24 app cũ, xếp lại theo 5 cột; trang 2 giữ 6 app còn lại.
        assertEquals(2, result.pages.size)
        assertEquals(4 to 0, result.findItem("app4")?.let { it.x to it.y })
        assertEquals(0 to 1, result.findItem("app5")?.let { it.x to it.y })
        assertValid(result)
    }

    @Test
    fun changeGrid_toSmaller_pushesOverflowToNextPage() {
        val layout = HomeLayoutReducer.createDefault(keys(24), emptyList())
        val result = HomeLayoutReducer.changeGrid(layout, GridSize(4, 5))

        assertEquals(2, result.pages.size)
        assertEquals(20, result.pages[0].size)
        assertEquals(listOf("app20", "app21", "app22", "app23"), result.pages[1].map { it.key })
        assertValid(result)
    }

    @Test
    fun changeGrid_overflowGoesBeforeNextPageApps() {
        val layout = HomeLayout(
            pages = listOf(
                keys(24).mapIndexed { i, key -> GridItem(key, i % 4, i / 4) },
                listOf(GridItem("next", 0, 0)),
            ),
        )
        val result = HomeLayoutReducer.changeGrid(layout, GridSize(4, 5))
        assertEquals(listOf("app20", "app21", "app22", "app23", "next"), result.pages[1].map { it.key })
        assertValid(result)
    }

    @Test
    fun changeGrid_keepsWidgetPositionAndClampsMediumWidth() {
        val layout = HomeLayout(
            grid = GridSize(5, 7),
            pages = listOf(
                listOf(GridItem(weather, 0, 0, 5, 2), GridItem(clock, 3, 5, 2, 2), GridItem("a", 0, 2)),
            ),
        )
        val result = HomeLayoutReducer.changeGrid(layout, GridSize(4, 6))

        assertEquals(GridItem(weather, 0, 0, 4, 2), result.findItem(weather))
        // Đồng hồ ở (3,5) vượt lưới 4x6: kéo vào trong lưới, sát góc cũ nhất có thể.
        assertEquals(GridItem(clock, 2, 4, 2, 2), result.findItem(clock))
        assertEquals(0 to 2, result.findItem("a")?.let { it.x to it.y })
        assertValid(result)
    }

    @Test
    fun changeGrid_toMoreColumns_widensMediumWidgetToFullRow() {
        val layout = HomeLayoutReducer.addWidget(
            HomeLayoutReducer.createDefault(keys(10), emptyList()), weather, 4, 2, page = 0,
        )
        val result = HomeLayoutReducer.changeGrid(layout, GridSize(5, 6))

        assertEquals(5, result.findItem(weather)?.spanX)
        assertEquals(0, result.findItem(weather)?.x)
        assertEquals(keys(10).toSet(), result.homeKeys().toSet() - weather)
        assertValid(result)

        // Đổi về 4 cột thì widget thu lại vừa trang.
        val back = HomeLayoutReducer.changeGrid(result, GridSize(4, 6))
        assertEquals(4, back.findItem(weather)?.spanX)
        assertValid(back)
    }

    @Test
    fun reconcile_widensMediumWidgetSavedWithOldGrid_andAppsMakeRoom() {
        // Bố cục lưu từ bản cũ: lưới 5 cột nhưng widget Vừa vẫn rộng 4, app nằm ở cột còn lại.
        val layout = HomeLayout(
            grid = GridSize(5, 6),
            pages = listOf(listOf(GridItem("a", 0, 0), GridItem(weather, 1, 0, 4, 2), GridItem(clock, 0, 2, 2, 2), GridItem("b", 0, 1))),
        )
        val result = HomeLayoutReducer.reconcile(layout, listOf("a", "b"))

        assertEquals(GridItem(weather, 0, 0, 5, 2), result.findItem(weather))
        assertEquals(GridItem(clock, 0, 2, 2, 2), result.findItem(clock))
        assertEquals(setOf("a", "b", weather, clock), result.homeKeys().toSet())
        assertEquals(1, result.pages.size)
        assertValid(result)
        // Lần đọc sau không đổi gì thêm.
        assertEquals(result, HomeLayoutReducer.reconcile(result, listOf("a", "b")))
    }

    @Test
    fun changeGrid_sameGrid_returnsSameLayout() {
        val layout = HomeLayoutReducer.createDefault(keys(5), emptyList())
        assertTrue(layout === HomeLayoutReducer.changeGrid(layout, GridSize.DEFAULT))
    }

    @Test
    fun addWidget_usesFirstFreeAreaOnPage() {
        val layout = HomeLayoutReducer.createDefault(keys(5), emptyList())
        val result = HomeLayoutReducer.addWidget(layout, clock, 2, 2, page = 0)

        // Hàng 0 đầy, hàng 1 có app4 ở (0,1): khoảng 2x2 trống đầu tiên là (1,1).
        assertEquals(GridItem(clock, 1, 1, 2, 2), result.findItem(clock))
        assertValid(result)
    }

    @Test
    fun addWidget_onFullPage_pushesAppsToNextPage() {
        val layout = HomeLayoutReducer.createDefault(keys(24), emptyList())
        val result = HomeLayoutReducer.addWidget(layout, weather, 4, 2, page = 0)

        assertEquals(GridItem(weather, 0, 0, 4, 2), result.findItem(weather))
        assertEquals(keys(24).toSet(), result.homeKeys().toSet() - weather)
        assertEquals(2, result.pages.size)
        assertValid(result)
    }

    @Test
    fun addWidget_ignoresAppKeysAndDuplicates() {
        val layout = HomeLayoutReducer.createDefault(keys(2), emptyList())
        assertTrue(layout === HomeLayoutReducer.addWidget(layout, "app/main", 2, 2, 0))
        val once = HomeLayoutReducer.addWidget(layout, clock, 2, 2, 0)
        assertTrue(once === HomeLayoutReducer.addWidget(once, clock, 2, 2, 0))
    }

    @Test
    fun removeWidget_dropsItAndEmptyPage() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem("a", 0, 0)), listOf(GridItem(clock, 0, 0, 2, 2))))
        val result = HomeLayoutReducer.removeWidget(layout, clock)
        assertNull(result.findItem(clock))
        assertEquals(1, result.pages.size)
    }

    @Test
    fun reconcile_keepsWidgetsThatAreNotInstalledApps() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem(clock, 0, 0, 2, 2), GridItem("gone", 2, 0))))
        val result = HomeLayoutReducer.reconcile(layout, listOf("a"))
        assertEquals(GridItem(clock, 0, 0, 2, 2), result.findItem(clock))
        assertNull(result.findItem("gone"))
        assertNotNull(result.findItem("a"))
        assertValid(result)
    }

    @Test
    fun reconcile_widgetOutsideSmallerGrid_movesToNewPageInsteadOfBecomingApp() {
        val layout = HomeLayout(
            grid = GridSize(4, 5),
            pages = listOf(keys(20).mapIndexed { i, key -> GridItem(key, i % 4, i / 4) } + GridItem(clock, 0, 5, 2, 2)),
        )
        val result = HomeLayoutReducer.reconcile(layout, keys(20))
        assertEquals(1, result.pageIndexOf(clock))
        assertEquals(2, result.findItem(clock)?.spanX)
        assertValid(result)
    }

    @Test
    fun moveItem_widgetCannotGoToDock_butMovesOnPage() {
        val layout = HomeLayout(pages = listOf(listOf(GridItem(clock, 0, 0, 2, 2))))
        assertNull(HomeLayoutReducer.moveItem(layout, clock, DropTarget.Dock(0)))

        val moved = HomeLayoutReducer.moveItem(layout, clock, DropTarget.Page(0, 2, 4))
        assertEquals(GridItem(clock, 2, 4, 2, 2), moved?.findItem(clock))
    }

    @Test
    fun moveItem_respectsLargerGrid() {
        val layout = HomeLayoutReducer.createDefault(keys(3), emptyList(), GridSize(5, 7))
        val moved = HomeLayoutReducer.moveItem(layout, "app0", DropTarget.Page(0, 4, 6))
        assertEquals(4 to 6, moved?.findItem("app0")?.let { it.x to it.y })
    }

    @Test
    fun widgetKey_parsesKindAndSize() {
        assertEquals(WidgetKind.WEATHER, HomeWidget.parse(weather)?.kind)
        assertNull(HomeWidget.parse("com.app/.Main"))
        assertNull(HomeWidget.parse("widget:unknown:1"))
        assertEquals(WidgetSize.LARGE, WidgetSize.of(GridItem(weather, 0, 0, 4, 4)))
        assertEquals(WidgetSize.MEDIUM, WidgetSize.of(GridItem(weather, 0, 0, 4, 2)))
        assertEquals(WidgetSize.SMALL, WidgetSize.of(GridItem(clock, 0, 0, 2, 2)))
        assertEquals(5, WidgetSize.MEDIUM.spanX(GridSize(5, 7)))
        assertEquals(5, WidgetSize.LARGE.spanX(GridSize(5, 7)))
        assertEquals(4, WidgetSize.LARGE.spanY())
    }

    @Test
    fun addWidget_large_fitsOn4x5_4x6_and4x7Grids() {
        val grids = listOf(GridSize(4, 5), GridSize(4, 6), GridSize(4, 7))
        grids.forEach { grid ->
            val layout = HomeLayoutReducer.createDefault(keys(grid.cellCount), emptyList(), grid)
            val result = HomeLayoutReducer.addWidget(
                layout = layout,
                key = weather,
                spanX = WidgetSize.LARGE.spanX(grid),
                spanY = WidgetSize.LARGE.spanY(),
                page = 0,
            )
            assertEquals(GridItem(weather, 0, 0, grid.columns, 4), result.findItem(weather))
            assertEquals(keys(grid.cellCount).toSet(), result.homeKeys().toSet() - weather)
            assertValid(result)
        }
    }

    @Test
    fun changeGrid_preservesLargeWidgetSpanYAndUpdatesSpanX() {
        val initial = HomeLayout(
            grid = GridSize(4, 6),
            pages = listOf(listOf(GridItem(weather, 0, 0, 4, 4), GridItem("a", 0, 4))),
        )
        val expanded = HomeLayoutReducer.changeGrid(initial, GridSize(5, 7))
        assertEquals(GridItem(weather, 0, 0, 5, 4), expanded.findItem(weather))
        assertValid(expanded)

        val compact = HomeLayoutReducer.changeGrid(expanded, GridSize(4, 5))
        assertEquals(GridItem(weather, 0, 0, 4, 4), compact.findItem(weather))
        assertValid(compact)
    }

    @Test
    fun resizeWidget_smallToMedium_mediumToLarge_andLargeToSmall() {
        val initial = HomeLayout(
            grid = GridSize(4, 6),
            pages = listOf(listOf(GridItem(clock, 0, 0, 2, 2))),
        )
        val medium = HomeLayoutReducer.resizeWidget(initial, clock, WidgetSize.MEDIUM)
        assertEquals(GridItem(clock, 0, 0, 4, 2), medium.findItem(clock))
        assertValid(medium)

        val large = HomeLayoutReducer.resizeWidget(medium, clock, WidgetSize.LARGE)
        assertEquals(GridItem(clock, 0, 0, 4, 4), large.findItem(clock))
        assertValid(large)

        val small = HomeLayoutReducer.resizeWidget(large, clock, WidgetSize.SMALL)
        assertEquals(GridItem(clock, 0, 0, 2, 2), small.findItem(clock))
        assertValid(small)
    }

    @Test
    fun resizeWidget_clampsPositionWhenAtRightOrBottomEdge() {
        val initial = HomeLayout(
            grid = GridSize(4, 6),
            pages = listOf(listOf(GridItem(clock, 2, 4, 2, 2))),
        )
        val medium = HomeLayoutReducer.resizeWidget(initial, clock, WidgetSize.MEDIUM)
        assertEquals(GridItem(clock, 0, 4, 4, 2), medium.findItem(clock))
        assertValid(medium)

        val large = HomeLayoutReducer.resizeWidget(medium, clock, WidgetSize.LARGE)
        assertEquals(GridItem(clock, 0, 2, 4, 4), large.findItem(clock))
        assertValid(large)
    }

    @Test
    fun resizeWidget_pushesOverlappingAppsWithoutLosingAny() {
        val layout = HomeLayoutReducer.addWidget(
            HomeLayoutReducer.createDefault(keys(20), emptyList(), GridSize(4, 6)),
            clock,
            spanX = 2,
            spanY = 2,
            page = 0,
        )
        val resized = HomeLayoutReducer.resizeWidget(layout, clock, WidgetSize.LARGE)
        assertEquals(4, resized.findItem(clock)?.spanX)
        assertEquals(4, resized.findItem(clock)?.spanY)
        assertEquals(keys(20).toSet(), resized.homeKeys().toSet() - clock)
        assertValid(resized)
    }

    @Test
    fun resizeWidget_ignoresMissingOrAppKey() {
        val layout = HomeLayoutReducer.createDefault(keys(4), emptyList())
        assertTrue(layout === HomeLayoutReducer.resizeWidget(layout, "app0", WidgetSize.LARGE))
        assertTrue(layout === HomeLayoutReducer.resizeWidget(layout, clock, WidgetSize.MEDIUM))
    }

    @Test
    fun createDefault_withDefaultWidgets_placesWidgetsAtTopAndFillsRemainingCells() {
        val defaultWidgets = listOf(WidgetKind.WEATHER to WidgetSize.SMALL, WidgetKind.CALENDAR to WidgetSize.SMALL)
        val layout = HomeLayoutReducer.createDefault(
            sortedKeys = keys(20),
            preferredDock = emptyList(),
            grid = GridSize(4, 6),
            defaultWidgets = defaultWidgets,
        )

        assertEquals(2, layout.pages.size)
        val weatherKey = HomeWidget.createKey(WidgetKind.WEATHER, "default_0")
        val calendarKey = HomeWidget.createKey(WidgetKind.CALENDAR, "default_1")
        assertEquals(GridItem(weatherKey, 0, 0, 2, 2), layout.findItem(weatherKey))
        assertEquals(GridItem(calendarKey, 2, 0, 2, 2), layout.findItem(calendarKey))
        // 16 apps fill rows 2..5 on page 0; remaining 4 apps go to page 1.
        assertEquals(18, layout.pages[0].size)
        assertEquals(0 to 2, layout.findItem("app0")?.let { it.x to it.y })
        assertEquals(3 to 5, layout.findItem("app15")?.let { it.x to it.y })
        assertEquals(listOf("app16", "app17", "app18", "app19"), layout.pages[1].map { it.key })
        assertValid(layout)
    }

    @Test
    fun createDefault_withDefaultWidgetsAndNoApps_keepsPage0WithWidgets() {
        val defaultWidgets = listOf(WidgetKind.WEATHER to WidgetSize.SMALL, WidgetKind.CALENDAR to WidgetSize.SMALL)
        val layout = HomeLayoutReducer.createDefault(
            sortedKeys = emptyList(),
            preferredDock = emptyList(),
            grid = GridSize(4, 6),
            defaultWidgets = defaultWidgets,
        )

        assertEquals(1, layout.pages.size)
        assertEquals(2, layout.pages[0].size)
        assertValid(layout)
    }
}
