package com.phamthang.base.ui.feature.theme.detail

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.base.R
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.theme.IconPackItem
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.domain.model.theme.ThemeDownloadException
import com.phamthang.launcher.domain.model.theme.ThemeItem
import com.phamthang.launcher.domain.model.theme.WallpaperItem
import com.phamthang.launcher.domain.model.theme.WidgetSetItem
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.domain.repository.ThemeApplyRepository
import com.phamthang.launcher.domain.repository.ThemeCatalogRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ThemeDetailVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val catalogRepository: ThemeCatalogRepository = mockk()
    private val themeRepository: LauncherThemeRepository = mockk()
    private val applyRepository: ThemeApplyRepository = mockk()

    private fun createViewModel(themeId: String?): ThemeDetailVM {
        val handle = if (themeId == null) {
            SavedStateHandle()
        } else {
            SavedStateHandle(mapOf(ThemeNavArgs.EXTRA_THEME_ID to themeId))
        }
        return ThemeDetailVM(
            savedStateHandle = handle,
            catalogRepository = catalogRepository,
            themeRepository = themeRepository,
            applyRepository = applyRepository,
        )
    }

    @Test
    fun blankThemeId_emitsErrorWithoutQueryingCatalog() = runTest {
        val vm = createViewModel("   ")
        advanceUntilIdle()

        assertEquals(ThemeDetailUiState.Error, vm.uiState.value)
        coVerify(exactly = 0) { catalogRepository.getTheme(any()) }
    }

    @Test
    fun missingTheme_emitsError() = runTest {
        coEvery { catalogRepository.getTheme("missing") } returns Result.failure(NoSuchElementException("not found"))

        val vm = createViewModel("missing")
        advanceUntilIdle()

        assertEquals(ThemeDetailUiState.Error, vm.uiState.value)
    }

    @Test
    fun steps_omitsMissingThemeParts() = runTest {
        val iconsAndWallpaperOnly = themeItem(id = "t1", hasIcons = true, hasWidgets = false, hasWallpaper = true)
        coEvery { catalogRepository.getTheme("t1") } returns Result.success(iconsAndWallpaperOnly)

        val vm = createViewModel("t1")
        advanceUntilIdle()

        val content = vm.uiState.value as ThemeDetailUiState.Content
        assertEquals(
            listOf(ThemeWizardStep.OVERVIEW, ThemeWizardStep.ICONS, ThemeWizardStep.WALLPAPER),
            content.steps,
        )
    }

    @Test
    fun onPrimaryAction_advancesOverviewToIconsToWallpaperAndPersistsActiveThemeId() = runTest {
        val fullTheme = themeItem(id = "full", hasIcons = true, hasWidgets = true, hasWallpaper = true)
        coEvery { catalogRepository.getTheme("full") } returns Result.success(fullTheme)
        coEvery { applyRepository.applyIcons(fullTheme, any()) } returns Result.success(Unit)
        coEvery { applyRepository.useForNewWidgets(fullTheme, any()) } returns Result.success(Unit)
        coEvery { applyRepository.applyWallpaper(fullTheme, 1080, 2400, any()) } returns Result.success(Unit)
        coEvery { themeRepository.setActiveThemeId("full") } returns Result.success(Unit)

        val vm = createViewModel("full")
        advanceUntilIdle()

        vm.events.test {
            vm.onPrimaryAction(1080, 2400)
            assertEquals(ThemeWizardStep.ICONS, (vm.uiState.value as ThemeDetailUiState.Content).step)

            vm.onPrimaryAction(1080, 2400)
            advanceUntilIdle()
            val afterIcons = vm.uiState.value as ThemeDetailUiState.Content
            assertTrue(afterIcons.iconsApplied)
            assertEquals(ThemeWizardStep.WIDGET, afterIcons.step)
            assertEquals(ThemeDetailEvent.ShowMessage(R.string.theme_applied), awaitItem())

            // Primary action on WIDGET step is a no-op.
            vm.onPrimaryAction(1080, 2400)
            advanceUntilIdle()
            assertEquals(ThemeWizardStep.WIDGET, (vm.uiState.value as ThemeDetailUiState.Content).step)

            vm.selectStep(ThemeWizardStep.WALLPAPER)
            vm.onPrimaryAction(1080, 2400)
            advanceUntilIdle()

            val finalState = vm.uiState.value as ThemeDetailUiState.Content
            assertTrue(finalState.wallpaperApplied)
            assertNull(finalState.applyProgress)
            assertEquals(ThemeDetailEvent.FinishWithResult(applied = true), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 1) { applyRepository.useForNewWidgets(fullTheme, any()) }
        coVerify(exactly = 1) { themeRepository.setActiveThemeId("full") }
    }

    @Test
    fun onPrimaryAction_wallpaperWithoutIconsDoesNotPersistActiveThemeId() = runTest {
        val fullTheme = themeItem(id = "wp_only_apply", hasIcons = true, hasWidgets = true, hasWallpaper = true)
        coEvery { catalogRepository.getTheme("wp_only_apply") } returns Result.success(fullTheme)
        coEvery { applyRepository.applyWallpaper(fullTheme, 1080, 2400, any()) } returns Result.success(Unit)

        val vm = createViewModel("wp_only_apply")
        advanceUntilIdle()
        vm.selectStep(ThemeWizardStep.WALLPAPER)

        vm.events.test {
            vm.onPrimaryAction(1080, 2400)
            advanceUntilIdle()

            assertEquals(ThemeDetailEvent.FinishWithResult(applied = true), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 0) { applyRepository.useForNewWidgets(any(), any()) }
        coVerify(exactly = 0) { themeRepository.setActiveThemeId(any()) }
    }

    @Test
    fun onSkipAndHandleBack_navigateWizardAndFinishWithAppliedFlag() = runTest {
        val theme = themeItem(id = "nav", hasIcons = true, hasWidgets = false, hasWallpaper = true)
        coEvery { catalogRepository.getTheme("nav") } returns Result.success(theme)

        val vm = createViewModel("nav")
        advanceUntilIdle()

        assertFalse(vm.handleBack())
        vm.onSkip() // no-op on OVERVIEW
        assertEquals(ThemeWizardStep.OVERVIEW, (vm.uiState.value as ThemeDetailUiState.Content).step)

        vm.selectStep(ThemeWizardStep.ICONS)
        assertTrue(vm.handleBack())
        assertEquals(ThemeWizardStep.OVERVIEW, (vm.uiState.value as ThemeDetailUiState.Content).step)

        vm.selectStep(ThemeWizardStep.ICONS)
        vm.onSkip()
        assertEquals(ThemeWizardStep.WALLPAPER, (vm.uiState.value as ThemeDetailUiState.Content).step)

        vm.events.test {
            vm.onSkip()
            advanceUntilIdle()
            assertEquals(ThemeDetailEvent.FinishWithResult(applied = false), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun applyWidgets_emitsAppliedMessageWhenCountPositiveAndEmptyMessageWhenZero() = runTest {
        val theme = themeItem(id = "widgets", hasIcons = false, hasWidgets = true, hasWallpaper = false)
        coEvery { catalogRepository.getTheme("widgets") } returns Result.success(theme)
        coEvery {
            applyRepository.applyWidgets(theme, setOf(WidgetKind.CLOCK), any())
        } returns Result.success(2)
        coEvery {
            applyRepository.applyWidgets(theme, setOf(WidgetKind.CALENDAR), any())
        } returns Result.success(0)

        val vm = createViewModel("widgets")
        advanceUntilIdle()

        vm.events.test {
            vm.applyWidgets(listOf(WidgetKind.CALENDAR))
            advanceUntilIdle()
            assertEquals(ThemeDetailEvent.ShowMessage(R.string.theme_no_widget_on_home), awaitItem())
            assertFalse((vm.uiState.value as ThemeDetailUiState.Content).widgetsApplied)

            vm.applyWidgets(listOf(WidgetKind.CLOCK))
            advanceUntilIdle()
            assertEquals(ThemeDetailEvent.ShowMessage(R.string.theme_applied), awaitItem())
            assertTrue((vm.uiState.value as ThemeDetailUiState.Content).widgetsApplied)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun applyIcons_failureShowsDownloadErrorResAndClearsProgress() = runTest {
        val theme = themeItem(id = "fail", hasIcons = true, hasWidgets = false, hasWallpaper = false)
        coEvery { catalogRepository.getTheme("fail") } returns Result.success(theme)
        coEvery {
            applyRepository.applyIcons(theme, any())
        } returns Result.failure(ThemeDownloadException(IOException("timeout")))

        val vm = createViewModel("fail")
        advanceUntilIdle()
        vm.selectStep(ThemeWizardStep.ICONS)

        vm.events.test {
            vm.onPrimaryAction(1080, 2400)
            advanceUntilIdle()

            assertEquals(ThemeDetailEvent.ShowMessage(R.string.theme_download_failed), awaitItem())
            val content = vm.uiState.value as ThemeDetailUiState.Content
            assertFalse(content.iconsApplied)
            assertNull(content.applyProgress)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun cancelApply_cancelsInFlightJobAndClearsProgress() = runTest {
        val theme = themeItem(id = "cancel", hasIcons = true, hasWidgets = false, hasWallpaper = true)
        coEvery { catalogRepository.getTheme("cancel") } returns Result.success(theme)
        coEvery { applyRepository.applyIcons(theme, any()) } coAnswers { awaitCancellation() }

        val vm = createViewModel("cancel")
        advanceUntilIdle()
        vm.selectStep(ThemeWizardStep.ICONS)

        vm.onPrimaryAction(1080, 2400)
        runCurrent()
        assertEquals(0, (vm.uiState.value as ThemeDetailUiState.Content).applyProgress)

        vm.cancelApply()
        advanceUntilIdle()

        val content = vm.uiState.value as ThemeDetailUiState.Content
        assertNull(content.applyProgress)
        assertFalse(content.iconsApplied)
        assertEquals(ThemeWizardStep.ICONS, content.step)
        coVerify(exactly = 1) { applyRepository.applyIcons(theme, any()) }
    }

    private fun themeItem(
        id: String,
        hasIcons: Boolean,
        hasWidgets: Boolean,
        hasWallpaper: Boolean,
    ): ThemeItem = ThemeItem(
        id = id,
        name = "Theme $id",
        categoryId = "cat",
        version = 1,
        thumbnail = "https://example.com/$id/thumb.png",
        wallpaper = if (hasWallpaper) {
            WallpaperItem(id, "WP", "cat", "https://example.com/$id/wp.png", "https://example.com/$id/wp_t.png")
        } else {
            null
        },
        iconPack = if (hasIcons) {
            IconPackItem(id, "Icons", "cat", null, mapOf(IconSlot.PHONE to "https://example.com/$id/phone.png"))
        } else {
            null
        },
        widgetSet = if (hasWidgets) {
            WidgetSetItem(id, "Widgets", "cat", colors = null, backgrounds = emptyMap())
        } else {
            null
        },
    )
}
