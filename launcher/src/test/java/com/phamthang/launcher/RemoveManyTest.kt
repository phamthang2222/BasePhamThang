package com.phamthang.launcher

import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.presentation.home.state.LauncherUiState
import com.phamthang.launcher.domain.logic.HomeLayoutReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gỡ nhiều mục đã chọn khỏi màn hình chính, và ẩn rồi hiện lại một app. */
class RemoveManyTest {

    private val widget = HomeWidget.createKey(WidgetKind.CLOCK, "w1")
    private val layout = HomeLayout(
        pages = listOf(
            listOf(GridItem(widget, 0, 0, 2, 2), GridItem("a", 2, 0), GridItem("b", 3, 0)),
            listOf(GridItem("c", 0, 0)),
        ),
        dock = listOf("d"),
    )

    @Test
    fun removeMany_keepsAppsInLibraryButDropsWidgets() {
        val result = HomeLayoutReducer.removeFromHome(layout, setOf(widget, "a", "c"))
        assertEquals(listOf(listOf(GridItem("b", 3, 0))), result.pages)
        assertEquals(setOf("a", "c"), result.libraryOnly)
        assertEquals(listOf("d"), result.dock)
    }

    @Test
    fun removeEverything_keepsOneEmptyPage() {
        val result = HomeLayoutReducer.removeFromHome(layout, setOf(widget, "a", "b", "c", "d"))
        assertEquals(listOf(emptyList<GridItem>()), result.pages)
        assertTrue(result.dock.isEmpty())
    }

    /** App đang ẩn được bỏ khỏi danh sách app: rời cả trang, Dock và Thư viện; hiện lại thì về cuối màn Home. */
    @Test
    fun hiddenApp_leavesHomeAndComesBackAtTheEnd() {
        val withLibraryOnly = layout.copy(libraryOnly = setOf("e"))
        val hidden = HomeLayoutReducer.reconcile(withLibraryOnly, listOf("b", "c"))
        listOf("a", "d", "e").forEach { assertFalse(hidden.isOnHome(it)) }
        assertTrue(hidden.libraryOnly.isEmpty())
        assertEquals(0, hidden.pageIndexOf(widget))

        val shown = HomeLayoutReducer.reconcile(hidden, listOf("a", "b", "c"))
        assertEquals(1, shown.pageIndexOf("a"))
        assertEquals(hidden.findItem("b"), shown.findItem("b"))
    }

    @Test
    fun selectedOnHome_ignoresAppsNoLongerOnAPage() {
        val state = LauncherUiState.Ready(layout = layout, isSelectMode = true, selectedKeys = setOf("a", widget, "d", "gone"))
        assertEquals(setOf("a", widget), state.selectedOnHome)
    }
}
