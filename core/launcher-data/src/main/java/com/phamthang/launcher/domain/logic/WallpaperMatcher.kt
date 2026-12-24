package com.phamthang.launcher.domain.logic

/**
 * Xác định ảnh hình nền launcher đã lưu có còn là hình nền đang hiện trên máy không.
 * Viết thuần Kotlin (màu là số ARGB) để unit test được.
 *
 * Mã hình nền của hệ thống là cách so nhanh nhất, nhưng không đủ: mã có thể đổi dù ảnh vẫn như cũ
 * (tuỳ hãng máy). Khi mã khác thì so thêm bộ màu chủ đạo của hình nền.
 */
internal object WallpaperMatcher {

    /** Khoảng cách màu tối đa (trong không gian RGB) để coi hai màu là một. */
    private const val MAX_COLOR_DISTANCE = 40

    /** Hai mã đều đọc được và trùng nhau: chắc chắn vẫn là hình nền đã lưu. */
    fun isSameId(savedId: Int, currentId: Int): Boolean = savedId > 0 && savedId == currentId

    /**
     * Hai bộ màu chủ đạo có phải của cùng một ảnh không: mỗi màu ở bộ này phải có màu gần giống ở bộ kia
     * và ngược lại (thứ tự màu có thể khác nhau). Thiếu một trong hai bộ thì không kết luận được: false.
     */
    fun isSameColors(first: List<Int>, second: List<Int>): Boolean {
        if (first.isEmpty() || second.isEmpty()) return false
        return first.all { color -> second.any { isClose(color, it) } } &&
            second.all { color -> first.any { isClose(color, it) } }
    }

    private fun isClose(first: Int, second: Int): Boolean {
        val red = (first shr 16 and 0xFF) - (second shr 16 and 0xFF)
        val green = (first shr 8 and 0xFF) - (second shr 8 and 0xFF)
        val blue = (first and 0xFF) - (second and 0xFF)
        return red * red + green * green + blue * blue <= MAX_COLOR_DISTANCE * MAX_COLOR_DISTANCE
    }
}
