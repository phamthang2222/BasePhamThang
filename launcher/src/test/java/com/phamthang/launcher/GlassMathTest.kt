package com.phamthang.launcher

import com.phamthang.launcher.presentation.glass.BoxBlur
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassMathTest {

    @Test
    fun blur_uniformImage_staysTheSame() {
        val color = 0xFF336699.toInt()
        val pixels = IntArray(6 * 4) { color }
        assertArrayEquals(pixels, BoxBlur.blur(pixels, 6, 4, radius = 2))
    }

    @Test
    fun blur_radiusZero_returnsCopy() {
        val pixels = intArrayOf(1, 2, 3, 4)
        val result = BoxBlur.blur(pixels, 2, 2, radius = 0)
        assertArrayEquals(pixels, result)
        assertTrue(result !== pixels)
    }

    @Test
    fun blur_spreadsBrightPixelToNeighbours_andKeepsInputUntouched() {
        val black = 0xFF000000.toInt()
        val pixels = IntArray(5 * 5) { black }
        pixels[12] = 0xFFFFFFFF.toInt()
        val original = pixels.copyOf()
        val result = BoxBlur.blur(pixels, 5, 5, radius = 1)
        assertArrayEquals(original, pixels)
        val centre = result[12] and 0xFF
        val neighbour = result[11] and 0xFF
        assertTrue("centre phải tối đi", centre in 1 until 255)
        assertTrue("điểm bên cạnh phải sáng lên", neighbour > 0)
        assertEquals(0xFF, result[0] ushr 24)
    }
}
