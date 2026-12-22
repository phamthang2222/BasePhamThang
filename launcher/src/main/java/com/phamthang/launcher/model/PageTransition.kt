package com.phamthang.launcher.model

/** Hiệu ứng khi vuốt giữa các trang Home (Chỉnh sửa → Hiệu ứng chuyển trang). */
enum class PageTransition {
    /** Trượt ngang thường, giống iOS. */
    SLIDE,

    /** Trang xoay như hai mặt của khối hộp. */
    CUBE,

    /** Trang cũ lùi ra sau và mờ dần. */
    DEPTH,

    /** Trang thu nhỏ khi vuốt, phóng to khi vào giữa. */
    ZOOM,

    /** Trang mới trượt đè lên trang cũ như xếp bài. */
    STACK;

    companion object {
        val DEFAULT = SLIDE

        /** Đọc hiệu ứng đã lưu; chuỗi lạ hoặc chưa lưu thì trả về [DEFAULT]. */
        fun fromId(id: String?): PageTransition = entries.firstOrNull { it.name == id } ?: DEFAULT
    }
}
