package com.phamthang.launcher.domain.model.home

/**
 * Kích thước lưới trang Home: [columns] cột x [rows] hàng.
 * Người dùng chọn trong Chỉnh sửa → Lưới; mặc định 4x6 giống iPhone.
 */
data class GridSize(val columns: Int, val rows: Int) {

    /** Số ô trên một trang. */
    val cellCount: Int get() = columns * rows

    /** Chuỗi lưu trong cài đặt, ví dụ "4x6". */
    val id: String get() = "${columns}x$rows"

    companion object {
        val DEFAULT = GridSize(HomeLayout.COLUMNS, HomeLayout.ROWS)

        /** Các lựa chọn trong menu, theo thứ tự hiển thị. */
        val OPTIONS = listOf(
            GridSize(4, 5),
            DEFAULT,
            GridSize(4, 7),
            GridSize(5, 6),
            GridSize(5, 7),
        )

        /** Đọc từ chuỗi "CxR"; chuỗi lạ hoặc không có trong [OPTIONS] thì trả về [DEFAULT]. */
        fun fromId(id: String?): GridSize = OPTIONS.firstOrNull { it.id == id } ?: DEFAULT
    }
}
