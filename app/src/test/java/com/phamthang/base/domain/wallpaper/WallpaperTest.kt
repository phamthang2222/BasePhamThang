package com.phamthang.base.domain.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperTest {

    @Test
    fun `type comes from the file ending`() {
        assertEquals(WallpaperType.VIDEO, wallpaper("a.MP4").type)
        assertEquals(WallpaperType.GIF, wallpaper("a.gif").type)
        assertEquals(WallpaperType.PHOTO, wallpaper("a.webp").type)
    }

    @Test
    fun `shows the downloaded file when there is one`() {
        assertEquals("server.jpg", wallpaper("server.jpg").displayPath)
        assertEquals("local.jpg", wallpaper("server.jpg").copy(localPath = "local.jpg").displayPath)
    }

    private fun wallpaper(path: String) = Wallpaper(id = 1, category = "Nature", path = path)
}
