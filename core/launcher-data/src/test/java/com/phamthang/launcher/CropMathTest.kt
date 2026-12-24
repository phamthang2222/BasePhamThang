package com.phamthang.launcher

import com.phamthang.launcher.domain.logic.CropMath
import com.phamthang.launcher.domain.logic.CropRect
import org.junit.Assert.assertEquals
import org.junit.Test

class CropMathTest {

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
