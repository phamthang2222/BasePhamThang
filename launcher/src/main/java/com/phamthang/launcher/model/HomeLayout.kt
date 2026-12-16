package com.phamthang.launcher.model

/**
 * Bố cục màn Home, chỉ chứa key của app để dễ lưu và so sánh (Undo/Redo).
 *
 * @property pages các trang Home, mỗi trang tối đa [PAGE_SIZE] app theo thứ tự hiển thị.
 * @property dock các app trên Dock, tối đa [DOCK_SIZE].
 * @property libraryOnly app đã bị "Xóa khỏi Màn hình chính", chỉ còn trong Thư viện ứng dụng.
 */
data class HomeLayout(
    val pages: List<List<String>> = listOf(emptyList()),
    val dock: List<String> = emptyList(),
    val libraryOnly: Set<String> = emptySet(),
) {
    fun pageIndexOf(key: String): Int = pages.indexOfFirst { key in it }

    fun isInDock(key: String): Boolean = key in dock

    companion object {
        const val COLUMNS = 4
        const val ROWS = 6
        const val PAGE_SIZE = COLUMNS * ROWS
        const val DOCK_SIZE = 4
    }
}
