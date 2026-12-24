package com.phamthang.launcher.presentation.glass

/**
 * Làm mờ ảnh ARGB bằng 3 lượt box blur (xấp xỉ Gaussian), viết thuần Kotlin để chạy được
 * trên mọi bản Android và unit test được không cần thiết bị.
 *
 * Dùng cho ảnh hình nền đã thu nhỏ (khoảng 1/8 màn hình) nên chi phí rất thấp.
 */
internal object BoxBlur {

    private const val PASSES = 3

    /** Trả về mảng mới đã làm mờ; [pixels] giữ nguyên. [radius] tính theo pixel của ảnh truyền vào. */
    fun blur(pixels: IntArray, width: Int, height: Int, radius: Int): IntArray {
        require(width > 0 && height > 0) { "Kích thước ảnh phải lớn hơn 0" }
        require(pixels.size == width * height) { "Số pixel không khớp kích thước" }
        if (radius <= 0) return pixels.copyOf()

        var source = pixels.copyOf()
        val target = IntArray(pixels.size)
        repeat(PASSES) {
            blurLine(source, target, width, height, radius, horizontal = true)
            blurLine(target, source, width, height, radius, horizontal = false)
        }
        return source
    }

    /** Một lượt trung bình trượt theo hàng (horizontal) hoặc theo cột; mép ảnh được kéo dài. */
    private fun blurLine(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int, horizontal: Boolean) {
        val lineCount = if (horizontal) height else width
        val lineLength = if (horizontal) width else height
        val window = radius * 2 + 1
        for (line in 0 until lineCount) {
            fun index(i: Int): Int {
                val clamped = i.coerceIn(0, lineLength - 1)
                return if (horizontal) line * width + clamped else clamped * width + line
            }

            var a = 0
            var r = 0
            var g = 0
            var b = 0
            for (i in -radius..radius) {
                val c = src[index(i)]
                a += c ushr 24
                r += (c shr 16) and 0xFF
                g += (c shr 8) and 0xFF
                b += c and 0xFF
            }
            for (i in 0 until lineLength) {
                dst[index(i)] = ((a / window) shl 24) or ((r / window) shl 16) or ((g / window) shl 8) or (b / window)
                val out = src[index(i - radius)]
                val inc = src[index(i + radius + 1)]
                a += (inc ushr 24) - (out ushr 24)
                r += ((inc shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                g += ((inc shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                b += (inc and 0xFF) - (out and 0xFF)
            }
        }
    }
}
