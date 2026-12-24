package com.phamthang.launcher

import com.phamthang.launcher.domain.model.home.DropTarget
import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.logic.HomeLayoutReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Auto arrange: dồn icon vào ô trống trong từng trang. */
class AutoArrangeTest {

    private val clock = HomeWidget.createKey(WidgetKind.CLOCK, "c1")

    /** App "a0", "a1"... nằm liền nhau từ ô đầu trang (lưới 4 cột). */
    private fun packed(count: Int) = (0 until count).map { GridItem("a$it", it % 4, it / 4) }

    private fun HomeLayout.cellOf(key: String) = findItem(key)?.let { it.x to it.y }

    @Test
    fun packsEachPageSeparately() {
        val layout = HomeLayout(
            pages = listOf(
                listOf(GridItem("a", 1, 0), GridItem("b", 3, 5)),
                listOf(GridItem("c", 2, 2)),
            ),
        )
        val result = HomeLayoutReducer.autoArrange(layout)
        assertEquals(listOf(GridItem("a", 0, 0), GridItem("b", 1, 0)), result.pages[0])
        assertEquals(listOf(GridItem("c", 0, 0)), result.pages[1])
    }

    @Test
    fun widgetStaysAndAppsFlowAroundIt() {
        val widget = GridItem(clock, 1, 0, 2, 2)
        val layout = HomeLayout(pages = listOf(listOf(widget, GridItem("a", 0, 3), GridItem("b", 1, 3), GridItem("c", 2, 3))))
        val result = HomeLayoutReducer.autoArrange(layout)
        assertEquals(widget, result.findItem(clock))
        assertEquals(listOf(0 to 0, 3 to 0, 0 to 1), listOf("a", "b", "c").map { result.cellOf(it) })
    }

    @Test
    fun packedLayout_returnsSameInstance() {
        val layout = HomeLayout(pages = listOf(packed(6)))
        assertTrue(layout === HomeLayoutReducer.autoArrange(layout))
    }

    @Test
    fun moveItem_landsOnDroppedCellWithoutGap() {
        val layout = HomeLayout(pages = listOf(packed(6)))
        val result = HomeLayoutReducer.moveItem(layout, "a0", DropTarget.Page(0, 3, 0), autoArrange = true)
        assertEquals(listOf("a1", "a2", "a3", "a0", "a4", "a5"), result?.pages?.first()?.map { it.key })
        assertEquals(3 to 0, result?.cellOf("a0"))
    }

    @Test
    fun moveItem_pastLastIcon_goesToEndOfPage() {
        val layout = HomeLayout(pages = listOf(packed(6)))
        val result = HomeLayoutReducer.moveItem(layout, "a0", DropTarget.Page(0, 3, 5), autoArrange = true)
        assertEquals(1 to 1, result?.cellOf("a0"))
    }

    @Test
    fun moveItem_onFullPage_keepsEveryIconOnPage() {
        val layout = HomeLayout(pages = listOf(packed(24), listOf(GridItem("z", 0, 0))))
        val result = HomeLayoutReducer.moveItem(layout, "a23", DropTarget.Page(0, 0, 0), autoArrange = true)
        assertEquals(listOf(24, 1), result?.pages?.map { it.size })
        assertEquals("a23", result?.pages?.first()?.first()?.key)
    }
}
