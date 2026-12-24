package com.phamthang.launcher.domain.model.home

/** Hiệu ứng khi vuốt giữa các trang Home (Chỉnh sửa → Hiệu ứng chuyển trang). */
enum class PageTransition {
    /** Trượt ngang mặc định. */
    DEFAULT,

    /** Tên hiển thị là Flip; các trang xoay như những mặt kề nhau của một khối lập phương. */
    FLIP,

    /** Trang thu nhỏ và mờ nhẹ khi rời khỏi giữa màn hình. */
    ZOOM_IN,

    /** Hai trang chồng lên nhau và mờ dần chuyển tiếp. */
    FADE;

    companion object {
        val INITIAL: PageTransition = DEFAULT

        fun fromId(id: String?): PageTransition = when (id) {
            "DEFAULT", "SLIDE" -> DEFAULT
            "FLIP", "CUBE" -> FLIP
            "ZOOM_IN", "ZOOM" -> ZOOM_IN
            "FADE", "DEPTH", "STACK" -> FADE
            else -> DEFAULT
        }
    }
}
