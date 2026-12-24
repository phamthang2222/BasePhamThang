package com.phamthang.launcher

import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.data.repository.ThemeCatalogRepositoryImpl
import com.phamthang.launcher.domain.repository.ServerThemeRepository
import com.phamthang.launcher.domain.model.theme.ThemeCatalog
import com.phamthang.launcher.domain.model.theme.ThemeCategory
import com.phamthang.launcher.domain.model.theme.ThemeItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class ThemeCatalogRepositoryTest {

    private val server = FakeServerRepository()
    private val repository = ThemeCatalogRepositoryImpl(server)

    @Test
    fun catalog_putsBundledThemeFirst_andKeepsServerCategories() = runTest {
        val catalog = repository.getCatalog().getOrThrow()

        assertEquals(listOf(BundledTheme.ID, "sleepy_kitty"), catalog.themes.map { it.id })
        assertEquals(listOf("outdoor_whimsy"), catalog.categories.map { it.id })
    }

    @Test
    fun serverError_isReported_butBundledThemeStillOpens() = runTest {
        server.result = Result.failure(IOException("offline"))

        assertTrue(repository.getCatalog().isFailure)
        assertEquals(BundledTheme.item, repository.getTheme(BundledTheme.ID).getOrThrow())
        assertTrue(repository.getTheme("sleepy_kitty").isFailure)
    }

    @Test
    fun getTheme_reusesShownCatalog_withoutCallingServerAgain() = runTest {
        repository.getCatalog()

        assertEquals("sleepy_kitty", repository.getTheme("sleepy_kitty").getOrThrow().id)
        assertEquals(1, server.calls)
        assertTrue(repository.getTheme("missing").isFailure)
    }

    @Test
    fun bundledTheme_onlyPointsToExistingAssets() {
        val theme = BundledTheme.item
        val iconPack = requireNotNull(theme.iconPack)
        val wallpaper = requireNotNull(theme.wallpaper)

        // Bộ icon có sẵn trong app chưa có icon máy tính.
        assertEquals(IconSlot.entries.toSet() - IconSlot.CALCULATOR, iconPack.icons.keys)
        (iconPack.icons.values + theme.thumbnail + wallpaper.url + wallpaper.thumbnail).forEach { url ->
            val asset = File("src/main/assets", url.removePrefix("file:///android_asset/"))
            assertTrue("Missing $asset", asset.isFile)
        }
    }

    @Test
    fun iconPackId_isThemeId_exceptForBundledTheme() {
        assertEquals("sleepy_kitty", BundledTheme.iconPackIdOf("sleepy_kitty"))
        assertEquals(BundledTheme.ICON_PACK_ID, BundledTheme.iconPackIdOf(BundledTheme.ID))
    }

    private class FakeServerRepository : ServerThemeRepository {
        var calls = 0
        var result = Result.success(
            ThemeCatalog(
                categories = listOf(ThemeCategory("outdoor_whimsy", "Outdoor Whimsy")),
                themes = listOf(
                    ThemeItem("sleepy_kitty", "Sleepy Kitty", "outdoor_whimsy", 1, "http://host/t.webp", null, null, null),
                ),
            ),
        )

        override suspend fun getCatalog(forceRefresh: Boolean): Result<ThemeCatalog> {
            calls++
            return result
        }
    }
}
