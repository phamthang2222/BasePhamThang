package com.phamthang.base.ui.feature.theme

import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.launcher.domain.model.theme.AppliedThemeState
import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.model.theme.IconPackItem
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.domain.model.theme.ThemeCatalog
import com.phamthang.launcher.domain.model.theme.ThemeCategory
import com.phamthang.launcher.domain.model.theme.ThemeItem
import com.phamthang.launcher.domain.model.theme.WallpaperItem
import com.phamthang.launcher.domain.model.theme.WidgetSetItem
import com.phamthang.launcher.domain.repository.CustomAppIconRepository
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.domain.repository.ThemeCatalogRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ThemeMainVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val catalogRepository: ThemeCatalogRepository = mockk()
    private val themeRepository: LauncherThemeRepository = mockk()
    private val customAppIconRepository: CustomAppIconRepository = mockk()
    private val appliedThemeState = MutableStateFlow(AppliedThemeState())

    private fun createViewModel(): ThemeMainVM {
        every { themeRepository.state } returns appliedThemeState
        return ThemeMainVM(
            catalogRepository = catalogRepository,
            themeRepository = themeRepository,
            customAppIconRepository = customAppIconRepository,
        )
    }

    @Test
    fun init_loadsCatalogAndFiltersCategoriesForCurrentTab() = runTest {
        val catNature = ThemeCategory("nature", "Nature")
        val catMinimal = ThemeCategory("minimal", "Minimal")
        val catWidgets = ThemeCategory("widgets_only", "Widgets Only")
        val fullTheme = themeItem("t1", "nature", hasIcons = true, hasWallpaper = true, hasWidgets = true)
        val wallpaperOnly = themeItem("t2", "minimal", hasIcons = false, hasWallpaper = true, hasWidgets = false)
        val widgetOnly = themeItem("t3", "widgets_only", hasIcons = false, hasWallpaper = false, hasWidgets = true)
        val catalog = ThemeCatalog(
            categories = listOf(catNature, catMinimal, catWidgets),
            themes = listOf(fullTheme, wallpaperOnly, widgetOnly),
        )
        coEvery { catalogRepository.getCatalog(false) } returns Result.success(catalog)

        val vm = createViewModel()
        assertEquals(ThemeContentState.Loading, vm.uiState.value.contentState)

        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(ThemeTab.THEME, state.selectedTab)
        assertEquals(listOf(catNature, catMinimal, catWidgets), state.categories)
        assertNull(state.selectedCategoryId)
        assertFalse(state.showResetIconAction)
        val entries = (state.contentState as ThemeContentState.Content).items
        assertEquals(listOf("t1", "t2", "t3"), entries.map { (it as ThemeGridEntry.Theme).theme.id })
        coVerify(exactly = 1) { catalogRepository.getCatalog(false) }
    }

    @Test
    fun selectTab_remembersCategoryPerTabAndTogglesResetIconAction() = runTest {
        val catA = ThemeCategory("a", "A")
        val catB = ThemeCategory("b", "B")
        val themeA = themeItem("t_a", "a", hasIcons = true, hasWallpaper = true, hasWidgets = false)
        val themeB = themeItem("t_b", "b", hasIcons = true, hasWallpaper = true, hasWidgets = true)
        val catalog = ThemeCatalog(
            categories = listOf(catA, catB),
            themes = listOf(themeA, themeB),
        )
        coEvery { catalogRepository.getCatalog(false) } returns Result.success(catalog)

        val vm = createViewModel()
        advanceUntilIdle()

        vm.selectCategory("a")
        assertEquals("a", vm.uiState.value.selectedCategoryId)
        assertEquals(
            listOf("t_a"),
            (vm.uiState.value.contentState as ThemeContentState.Content).items.map {
                (it as ThemeGridEntry.Theme).theme.id
            },
        )

        vm.selectTab(ThemeTab.ICONS)
        assertTrue(vm.uiState.value.showResetIconAction)
        assertNull(vm.uiState.value.selectedCategoryId)
        vm.selectCategory("b")
        assertEquals("b", vm.uiState.value.selectedCategoryId)

        vm.selectTab(ThemeTab.WIDGETS)
        assertFalse(vm.uiState.value.showResetIconAction)
        assertEquals(listOf(catB), vm.uiState.value.categories)
        assertNull(vm.uiState.value.selectedCategoryId)
        assertEquals(
            listOf("t_b"),
            (vm.uiState.value.contentState as ThemeContentState.Content).items.map {
                (it as ThemeGridEntry.WidgetSet).theme.id
            },
        )

        vm.selectTab(ThemeTab.THEME)
        assertEquals("a", vm.uiState.value.selectedCategoryId)
        assertFalse(vm.uiState.value.showResetIconAction)

        vm.selectTab(ThemeTab.ICONS)
        assertEquals("b", vm.uiState.value.selectedCategoryId)
        assertTrue(vm.uiState.value.showResetIconAction)

        vm.selectCategory(null)
        assertNull(vm.uiState.value.selectedCategoryId)
        assertEquals(2, (vm.uiState.value.contentState as ThemeContentState.Content).items.size)
    }

    @Test
    fun catalogFailure_fallsBackToBundledThemeAndLoadError_thenRetryLoadsServerCatalog() = runTest {
        val serverTheme = themeItem("server_1", "cat1", hasIcons = true, hasWallpaper = true, hasWidgets = true)
        val serverCatalog = ThemeCatalog(
            categories = listOf(ThemeCategory("cat1", "Cat 1")),
            themes = listOf(serverTheme),
        )
        coEvery { catalogRepository.getCatalog(false) } returns Result.failure(RuntimeException("offline"))
        coEvery { catalogRepository.getCatalog(true) } returns Result.success(serverCatalog)

        val vm = createViewModel()
        advanceUntilIdle()

        val fallbackItems = (vm.uiState.value.contentState as ThemeContentState.Content).items
        assertEquals(2, fallbackItems.size)
        assertEquals(BundledTheme.ID, (fallbackItems[0] as ThemeGridEntry.Theme).theme.id)
        assertEquals(ThemeGridEntry.LoadError(ThemeTab.THEME), fallbackItems[1])

        vm.selectTab(ThemeTab.WALLPAPER)
        val wallpaperFallback = (vm.uiState.value.contentState as ThemeContentState.Content).items
        assertEquals(BundledTheme.ID, (wallpaperFallback[0] as ThemeGridEntry.Wallpaper).theme.id)
        assertEquals(ThemeGridEntry.LoadError(ThemeTab.WALLPAPER), wallpaperFallback[1])

        vm.retry()
        advanceUntilIdle()

        val loadedItems = (vm.uiState.value.contentState as ThemeContentState.Content).items
        assertEquals(listOf("server_1"), loadedItems.map { (it as ThemeGridEntry.Wallpaper).theme.id })
        coVerify(exactly = 1) { catalogRepository.getCatalog(true) }
    }

    @Test
    fun catalogWithNoItemsForTab_emitsEmptyState() = runTest {
        val wallpaperOnly = themeItem("w1", "cat1", hasIcons = false, hasWallpaper = true, hasWidgets = false)
        coEvery { catalogRepository.getCatalog(false) } returns Result.success(
            ThemeCatalog(
                categories = listOf(ThemeCategory("cat1", "Cat 1")),
                themes = listOf(wallpaperOnly),
            ),
        )

        val vm = createViewModel()
        advanceUntilIdle()
        vm.selectTab(ThemeTab.ICONS)

        assertEquals(ThemeContentState.Empty, vm.uiState.value.contentState)
    }

    @Test
    fun isInUse_mapsThemeIconPackAndWallpaperIdsCorrectly() = runTest {
        val serverTheme = themeItem("neon", "c1", hasIcons = true, hasWallpaper = true, hasWidgets = true)
        coEvery { catalogRepository.getCatalog(false) } returns Result.success(
            ThemeCatalog(
                categories = listOf(ThemeCategory("c1", "C1")),
                themes = listOf(BundledTheme.item, serverTheme),
            ),
        )
        appliedThemeState.value = AppliedThemeState(
            activeThemeId = "neon",
            activeIconPackId = BundledTheme.ICON_PACK_ID,
            activeWallpaperId = "neon",
        )

        val vm = createViewModel()
        advanceUntilIdle()

        val themes = (vm.uiState.value.contentState as ThemeContentState.Content).items
            .map { it as ThemeGridEntry.Theme }
        assertEquals(mapOf(BundledTheme.ID to false, "neon" to true), themes.associate { it.theme.id to it.isInUse })

        vm.selectTab(ThemeTab.ICONS)
        val packs = (vm.uiState.value.contentState as ThemeContentState.Content).items
            .map { it as ThemeGridEntry.IconPack }
        assertEquals(mapOf(BundledTheme.ID to true, "neon" to false), packs.associate { it.theme.id to it.isInUse })

        appliedThemeState.value = appliedThemeState.value.copy(activeIconPackId = "neon")
        advanceUntilIdle()
        val updatedPacks = (vm.uiState.value.contentState as ThemeContentState.Content).items
            .map { it as ThemeGridEntry.IconPack }
        assertEquals(mapOf(BundledTheme.ID to false, "neon" to true), updatedPacks.associate { it.theme.id to it.isInUse })

        vm.selectTab(ThemeTab.WALLPAPER)
        val wallpapers = (vm.uiState.value.contentState as ThemeContentState.Content).items
            .map { it as ThemeGridEntry.Wallpaper }
        assertEquals(mapOf(BundledTheme.ID to false, "neon" to true), wallpapers.associate { it.theme.id to it.isInUse })
    }

    @Test
    fun resetIcons_successResetsCustomAndThemeIconPackAndEmitsSuccess() = runTest {
        coEvery { catalogRepository.getCatalog(false) } returns Result.success(ThemeCatalog(emptyList(), emptyList()))
        val gate = CompletableDeferred<Result<Unit>>()
        coEvery { customAppIconRepository.resetAll() } coAnswers { gate.await() }
        coEvery { themeRepository.resetIconPack() } returns Result.success(Unit)

        val vm = createViewModel()
        advanceUntilIdle()

        vm.events.test {
            vm.resetIcons()
            assertTrue(vm.uiState.value.isResettingIcons)

            vm.resetIcons() // ignored while already resetting
            gate.complete(Result.success(Unit))
            advanceUntilIdle()

            assertEquals(ThemeMainEvent.IconsResetSuccess, awaitItem())
            assertFalse(vm.uiState.value.isResettingIcons)
            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 1) { customAppIconRepository.resetAll() }
        coVerify(exactly = 1) { themeRepository.resetIconPack() }
    }

    @Test
    fun resetIcons_customResetFailureEmitsActionFailedWithoutResettingIconPack() = runTest {
        coEvery { catalogRepository.getCatalog(false) } returns Result.success(ThemeCatalog(emptyList(), emptyList()))
        coEvery { customAppIconRepository.resetAll() } returns Result.failure(RuntimeException("io"))

        val vm = createViewModel()
        advanceUntilIdle()

        vm.events.test {
            vm.resetIcons()
            advanceUntilIdle()

            assertEquals(ThemeMainEvent.ActionFailed, awaitItem())
            assertFalse(vm.uiState.value.isResettingIcons)
            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 0) { themeRepository.resetIconPack() }
    }

    @Test
    fun resetIcons_iconPackResetFailureEmitsActionFailed() = runTest {
        coEvery { catalogRepository.getCatalog(false) } returns Result.success(ThemeCatalog(emptyList(), emptyList()))
        coEvery { customAppIconRepository.resetAll() } returns Result.success(Unit)
        coEvery { themeRepository.resetIconPack() } returns Result.failure(RuntimeException("prefs"))

        val vm = createViewModel()
        advanceUntilIdle()

        vm.events.test {
            vm.resetIcons()
            advanceUntilIdle()

            assertEquals(ThemeMainEvent.ActionFailed, awaitItem())
            assertFalse(vm.uiState.value.isResettingIcons)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun themeItem(
        id: String,
        categoryId: String,
        hasIcons: Boolean,
        hasWallpaper: Boolean,
        hasWidgets: Boolean,
    ): ThemeItem = ThemeItem(
        id = id,
        name = "Theme $id",
        categoryId = categoryId,
        version = 1,
        thumbnail = "https://example.com/$id/thumb.png",
        wallpaper = if (hasWallpaper) {
            WallpaperItem(id, "WP $id", categoryId, "https://example.com/$id/wp.png", "https://example.com/$id/wp_t.png")
        } else {
            null
        },
        iconPack = if (hasIcons) {
            IconPackItem(id, "Icons $id", categoryId, null, mapOf(IconSlot.PHONE to "https://example.com/$id/phone.png"))
        } else {
            null
        },
        widgetSet = if (hasWidgets) {
            WidgetSetItem(id, "Widgets $id", categoryId, colors = null, backgrounds = emptyMap())
        } else {
            null
        },
    )
}
