package com.phamthang.base.camera

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class FrameConverterTest {

    // Brightness of a 4x2 sensor image, without colour:
    //  10  20  30  40
    //  50  60  70  80
    private val nv21 = byteArrayOf(10, 20, 30, 40, 50, 60, 70, 80) + ByteArray(4) { 128.toByte() }

    private fun convert(rotation: Int, isMirrored: Boolean): UprightImage =
        FrameConverter(maxSide = 100).convert(CameraFrame(nv21, 4, 2, rotation, isMirrored))

    private fun UprightImage.brightness() = pixels.map { it and 0xFF }.toIntArray()

    @Test
    fun `keeps an upright image as it is`() {
        val image = convert(rotation = 0, isMirrored = false)
        assertEquals(4, image.width)
        assertArrayEquals(intArrayOf(10, 20, 30, 40, 50, 60, 70, 80), image.brightness())
    }

    @Test
    fun `turns the back camera clockwise`() {
        val image = convert(rotation = 90, isMirrored = false)
        assertEquals(2, image.width)
        assertEquals(4, image.height)
        assertArrayEquals(intArrayOf(50, 10, 60, 20, 70, 30, 80, 40), image.brightness())
    }

    @Test
    fun `turns the front camera and mirrors it`() {
        val image = convert(rotation = 270, isMirrored = true)
        assertArrayEquals(intArrayOf(80, 40, 70, 30, 60, 20, 50, 10), image.brightness())
    }

    @Test
    fun `turns an image upside down`() {
        val image = convert(rotation = 180, isMirrored = false)
        assertArrayEquals(intArrayOf(80, 70, 60, 50, 40, 30, 20, 10), image.brightness())
    }

    @Test
    fun `reads V before U`() {
        val red = byteArrayOf(76, 76, 76, 76, 255.toByte(), 85)
        val pixel = FrameConverter(maxSide = 2).convert(CameraFrame(red, 2, 2, 0, false)).pixels[0]
        assertEquals(254.0, (pixel shr 16 and 0xFF).toDouble(), 2.0)
        assertEquals(0.0, (pixel shr 8 and 0xFF).toDouble(), 2.0)
        assertEquals(0.0, (pixel and 0xFF).toDouble(), 2.0)
    }

    @Test
    fun `scales down to the longest side`() {
        val frame = CameraFrame(ByteArray(1280 * 720 * 3 / 2), 1280, 720, 270, true)
        val image = FrameConverter(maxSide = 512).convert(frame)
        assertEquals(288, image.width)
        assertEquals(512, image.height)
    }
}
