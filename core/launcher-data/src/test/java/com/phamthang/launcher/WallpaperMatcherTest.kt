package com.phamthang.launcher

import com.phamthang.launcher.domain.logic.WallpaperMatcher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperMatcherTest {

    private val sunset = listOf(0xFFFF7E5F.toInt(), 0xFF8E54E9.toInt(), 0xFFFFB47B.toInt())
    private val ocean = listOf(0xFF1E90C8.toInt(), 0xFF0F4C81.toInt(), 0xFF6DD5ED.toInt())

    @Test
    fun sameId_onlyWhenBothAreReadableAndEqual() {
        assertTrue(WallpaperMatcher.isSameId(savedId = 7, currentId = 7))
        assertFalse(WallpaperMatcher.isSameId(savedId = 7, currentId = 8))
        assertFalse(WallpaperMatcher.isSameId(savedId = -1, currentId = -1))
    }

    @Test
    fun sameColors_ignoresOrderAndSmallDifferences() {
        val shifted = listOf(0xFF9058E4.toInt(), 0xFFFAB07F.toInt(), 0xFFFC8263.toInt())
        assertTrue(WallpaperMatcher.isSameColors(sunset, sunset))
        assertTrue(WallpaperMatcher.isSameColors(sunset, shifted))
    }

    @Test
    fun differentWallpaper_isNotMatched() {
        assertFalse(WallpaperMatcher.isSameColors(sunset, ocean))
        // Chỉ trùng một phần màu thì vẫn là ảnh khác.
        assertFalse(WallpaperMatcher.isSameColors(sunset, listOf(sunset[0], ocean[0])))
        assertFalse(WallpaperMatcher.isSameColors(listOf(sunset[0]), sunset))
    }

    @Test
    fun missingColors_areNotMatched() {
        assertFalse(WallpaperMatcher.isSameColors(emptyList(), sunset))
        assertFalse(WallpaperMatcher.isSameColors(sunset, emptyList()))
        assertFalse(WallpaperMatcher.isSameColors(emptyList(), emptyList()))
    }
}
