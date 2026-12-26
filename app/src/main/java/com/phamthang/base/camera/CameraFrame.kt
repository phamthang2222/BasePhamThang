package com.phamthang.base.camera

/** A raw camera frame. [data] is reused by the camera and is only valid during the callback. */
class CameraFrame(
    /** NV21: a full-size plane of brightness, then a half-size plane of V and U pairs. */
    val data: ByteArray,
    val width: Int,
    val height: Int,
    /** Clockwise turn that makes the image upright: 0, 90, 180 or 270. */
    val rotation: Int,
    /** True if the preview shows this camera like a mirror. */
    val isMirrored: Boolean
)

/** An upright ARGB image that looks like the preview. */
class UprightImage(val pixels: IntArray, val width: Int, val height: Int)

/**
 * Turns camera frames upright, mirrors them if needed and scales them down, all in one pass.
 * The returned image is reused by the next call.
 */
class FrameConverter(private val maxSide: Int) {

    private var image = UprightImage(IntArray(0), 0, 0)

    fun convert(frame: CameraFrame): UprightImage {
        val isSideways = frame.rotation % 180 != 0
        val fullWidth = if (isSideways) frame.height else frame.width
        val fullHeight = if (isSideways) frame.width else frame.height
        val scale = minOf(1f, maxSide / maxOf(fullWidth, fullHeight).toFloat())
        val width = (fullWidth * scale).toInt()
        val height = (fullHeight * scale).toInt()
        if (image.width != width || image.height != height) {
            image = UprightImage(IntArray(width * height), width, height)
        }

        val pixels = image.pixels
        for (y in 0 until height) {
            val fullY = y * fullHeight / height
            for (x in 0 until width) {
                val seenX = x * fullWidth / width
                val fullX = if (frame.isMirrored) fullWidth - 1 - seenX else seenX
                pixels[y * width + x] = when (frame.rotation) {
                    90 -> colorAt(frame, fullY, frame.height - 1 - fullX)
                    180 -> colorAt(frame, frame.width - 1 - fullX, frame.height - 1 - fullY)
                    270 -> colorAt(frame, frame.width - 1 - fullY, fullX)
                    else -> colorAt(frame, fullX, fullY)
                }
            }
        }
        return image
    }

    private fun colorAt(frame: CameraFrame, x: Int, y: Int): Int {
        val data = frame.data
        val luma = data[y * frame.width + x].toInt() and 0xFF
        val chroma = frame.width * frame.height + (y shr 1) * frame.width + (x and 1.inv())
        val v = (data[chroma].toInt() and 0xFF) - 128
        val u = (data[chroma + 1].toInt() and 0xFF) - 128
        // Full-range BT.601 in 10-bit fixed point.
        val red = (luma + (1436 * v shr 10)).coerceIn(0, 255)
        val green = (luma - (352 * u + 731 * v shr 10)).coerceIn(0, 255)
        val blue = (luma + (1815 * u shr 10)).coerceIn(0, 255)
        return (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
    }
}
