package com.phamthang.launcher.domain.model.home

/**
 * Một ô trên lưới trang Home. Toạ độ tính theo ô, gốc ở góc trên trái.
 * App luôn 1x1; widget ([HomeWidget]) chiếm nhiều ô qua spanX/spanY.
 */
data class GridItem(
    val key: String,
    val x: Int,
    val y: Int,
    val spanX: Int = 1,
    val spanY: Int = 1,
) {
    /** Ô (cellX, cellY) có nằm trong mục này không. */
    fun covers(cellX: Int, cellY: Int): Boolean =
        cellX in x until x + spanX && cellY in y until y + spanY

    /** Mục này có chồng lên [other] không (dùng ít nhất một ô chung). */
    fun overlaps(other: GridItem): Boolean =
        x < other.x + other.spanX && other.x < x + spanX &&
            y < other.y + other.spanY && other.y < y + spanY

    val isSingleCell: Boolean get() = spanX == 1 && spanY == 1
}

/** Nơi thả icon khi kéo. */
sealed interface DropTarget {
    /** Ô ([x], [y]) trên trang Home thứ [page]. */
    data class Page(val page: Int, val x: Int, val y: Int) : DropTarget

    /** Vị trí thứ [index] trên Dock. */
    data class Dock(val index: Int) : DropTarget
}

/**
 * Bố cục màn Home, chỉ chứa key của app để dễ lưu và so sánh.
 *
 * @property grid kích thước lưới mỗi trang (người dùng chọn, mặc định [COLUMNS]x[ROWS]).
 * @property pages các trang Home; mỗi trang là danh sách ô đã đặt trên lưới [grid], có thể có ô trống.
 * @property dock các app trên Dock theo thứ tự, tối đa [DOCK_SIZE].
 * @property libraryOnly app đã bị "Xóa khỏi Màn hình chính", chỉ còn trong Thư viện ứng dụng.
 */
data class HomeLayout(
    val grid: GridSize = GridSize.DEFAULT,
    val pages: List<List<GridItem>> = listOf(emptyList()),
    val dock: List<String> = emptyList(),
    val libraryOnly: Set<String> = emptySet(),
) {
    /** Trang đang chứa [key]; -1 nếu không nằm trên trang nào. */
    fun pageIndexOf(key: String): Int = pages.indexOfFirst { page -> page.any { it.key == key } }

    /** Ô đang chứa [key] trên các trang; null nếu không có. */
    fun findItem(key: String): GridItem? = pages.firstNotNullOfOrNull { page -> page.firstOrNull { it.key == key } }

    /** [key] có đang nằm trên Dock không. */
    fun isInDock(key: String): Boolean = key in dock

    /** [key] có đang nằm trên màn hình chính (một trang hoặc Dock) không. */
    fun isOnHome(key: String): Boolean = isInDock(key) || pageIndexOf(key) >= 0

    companion object {
        /** Lưới mặc định 4x6. Lưới đang dùng nằm ở [grid]. */
        const val COLUMNS = 4
        const val ROWS = 6

        /** Số ô của một trang ở lưới mặc định. */
        const val PAGE_SIZE = COLUMNS * ROWS

        /** Số app tối đa trên Dock. */
        const val DOCK_SIZE = 4
    }
}
