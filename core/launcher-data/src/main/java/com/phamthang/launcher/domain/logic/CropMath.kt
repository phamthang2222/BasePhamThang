package com.phamthang.launcher.domain.logic

/** Vùng chữ nhật số nguyên [left, top, right, bottom) không phụ thuộc Android để unit test. */
data class CropRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** Các phép tính cắt và thu nhỏ ảnh hình nền, viết thuần Kotlin để unit test được. */
object CropMath {

    /**
     * Vùng của ảnh nguồn [srcWidth]x[srcHeight] được hiện khi phóng ảnh phủ kín khung [dstWidth]x[dstHeight]
     * và căn giữa (center crop), giống cách hệ thống vẽ hình nền khi không cuộn.
     */
    fun centerCrop(srcWidth: Int, srcHeight: Int, dstWidth: Int, dstHeight: Int): CropRect {
        if (srcWidth <= 0 || srcHeight <= 0 || dstWidth <= 0 || dstHeight <= 0) return CropRect(0, 0, 0, 0)
        // So sánh tỉ lệ bằng phép nhân để tránh sai số số thực.
        return if (srcWidth.toLong() * dstHeight > dstWidth.toLong() * srcHeight) {
            // Ảnh rộng hơn khung: cắt bớt hai bên.
            val visibleWidth = (srcHeight.toLong() * dstWidth / dstHeight).toInt()
            val left = (srcWidth - visibleWidth) / 2
            CropRect(left, 0, left + visibleWidth, srcHeight)
        } else {
            // Ảnh cao hơn khung: cắt bớt trên dưới.
            val visibleHeight = (srcWidth.toLong() * dstHeight / dstWidth).toInt()
            val top = (srcHeight - visibleHeight) / 2
            CropRect(0, top, srcWidth, top + visibleHeight)
        }
    }

    /**
     * Đổi một vùng trên màn hình (pixel) sang vùng tương ứng trên ảnh nền đã làm mờ,
     * biết ảnh đó phủ đúng toàn màn hình [screenWidth]x[screenHeight].
     */
    fun screenToBitmap(
        screen: CropRect,
        screenWidth: Int,
        screenHeight: Int,
        bitmapWidth: Int,
        bitmapHeight: Int,
    ): CropRect {
        if (screenWidth <= 0 || screenHeight <= 0) return CropRect(0, 0, 0, 0)
        fun mapX(x: Int) = (x.toLong() * bitmapWidth / screenWidth).toInt()
        fun mapY(y: Int) = (y.toLong() * bitmapHeight / screenHeight).toInt()
        return CropRect(mapX(screen.left), mapY(screen.top), mapX(screen.right), mapY(screen.bottom))
    }

    /**
     * inSampleSize (luỹ thừa của 2) lớn nhất để ảnh giải mã vẫn phủ kín [reqWidth]x[reqHeight],
     * tránh tốn bộ nhớ khi đọc ảnh chụp lớn làm hình nền.
     */
    fun sampleSize(srcWidth: Int, srcHeight: Int, reqWidth: Int, reqHeight: Int): Int {
        if (srcWidth <= 0 || srcHeight <= 0 || reqWidth <= 0 || reqHeight <= 0) return 1
        var size = 1
        while (srcWidth / (size * 2) >= reqWidth && srcHeight / (size * 2) >= reqHeight) size *= 2
        return size
    }
}
