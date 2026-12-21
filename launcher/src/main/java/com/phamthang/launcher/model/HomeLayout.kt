package com.phamthang.launcher.model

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
    fun covers(cellX: Int, cellY: Int): Boolean =
        cellX in x until x + spanX && cellY in y until y + spanY

    fun overlaps(other: GridItem): Boolean =
        x < other.x + other.spanX && other.x < x + spanX &&
            y < other.y + other.spanY && other.y < y + spanY

    val isSingleCell: Boolean get() = spanX == 1 && spanY == 1
}

/** Nơi thả icon khi kéo. */
sealed interface DropTarget {
    data class Page(val page: Int, val x: Int, val y: Int) : DropTarget
    data class Dock(val index: Int) : DropTarget
}

/**
 * Bố cục màn Home, chỉ chứa key của app để dễ lưu và so sánh (Undo/Redo).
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
    fun pageIndexOf(key: String): Int = pages.indexOfFirst { page -> page.any { it.key == key } }

    fun findItem(key: String): GridItem? = pages.firstNotNullOfOrNull { page -> page.firstOrNull { it.key == key } }

    fun isInDock(key: String): Boolean = key in dock

    companion object {
        /** Lưới mặc định 4x6. Lưới đang dùng nằm ở [grid]. */
        const val COLUMNS = 4
        const val ROWS = 6
        const val PAGE_SIZE = COLUMNS * ROWS
        const val DOCK_SIZE = 4

        /** Số cột của các danh sách icon (Tìm kiếm, folder Thư viện), không phụ thuộc lưới Home. */
        const val LIST_COLUMNS = 4
    }
}
