package com.phamthang.launcher

import com.phamthang.launcher.glass.BoxBlur
import com.phamthang.launcher.glass.CropMath
import com.phamthang.launcher.glass.CropRect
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

    @Test
    fun centerCrop_widerImage_cropsSides() {
        // Ảnh 2000x1000 phủ màn hình dọc 1000x2000 => lấy dải giữa rộng 500.
        assertEquals(CropRect(750, 0, 1250, 1000), CropMath.centerCrop(2000, 1000, 1000, 2000))
    }

    @Test
    fun centerCrop_tallerImage_cropsTopAndBottom() {
        assertEquals(CropRect(0, 500, 1000, 1500), CropMath.centerCrop(1000, 2000, 1000, 1000))
    }

    @Test
    fun centerCrop_invalidSize_returnsEmpty() {
        assertEquals(CropRect(0, 0, 0, 0), CropMath.centerCrop(0, 10, 10, 10))
    }

    @Test
    fun screenToBitmap_scalesRegion() {
        val result = CropMath.screenToBitmap(CropRect(80, 1600, 1000, 1840), 1080, 2400, 135, 300)
        assertEquals(CropRect(10, 200, 125, 230), result)
    }

    @Test
    fun sampleSize_keepsImageLargerThanRequest() {
        assertEquals(4, CropMath.sampleSize(4000, 8000, 1000, 2000))
        assertEquals(2, CropMath.sampleSize(4000, 3000, 1080, 1500))
        assertEquals(1, CropMath.sampleSize(800, 600, 1080, 2400))
    }
}
