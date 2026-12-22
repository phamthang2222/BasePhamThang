package com.phamthang.launcher.model

/** Hiệu ứng khi vuốt giữa các trang Home (Chỉnh sửa → Hiệu ứng chuyển trang). */
enum class PageTransition {
    /** Trượt ngang mặc định. */
    DEFAULT,

    /** Lật trang 3D quanh trục dọc ở giữa màn hình. */
    FLIP,

    /** Trang thu nhỏ và mờ nhẹ khi rời khỏi giữa màn hình. */
    ZOOM_IN,

    /** Hai trang chồng lên nhau và mờ dần chuyển tiếp. */
    FADE;

    companion object {
        val INITIAL: PageTransition = DEFAULT

        /** Đọc hiệu ứng đã lưu (tương thích ngược với các tên cũ); chuỗi lạ hoặc null thì trả về [DEFAULT]. */
        fun fromId(id: String?): PageTransition = when (id) {
            "DEFAULT", "SLIDE" -> DEFAULT
            "FLIP", "CUBE" -> FLIP
            "ZOOM_IN", "ZOOM" -> ZOOM_IN
            "FADE", "DEPTH", "STACK" -> FADE
            else -> DEFAULT
        }
    }
}
