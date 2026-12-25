package com.phamthang.base.ui.feature.change_app_icon

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.base.R
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.model.theme.IconChoice
import com.phamthang.launcher.domain.model.theme.IconPackItem
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.domain.model.theme.ThemeCatalog
import com.phamthang.launcher.domain.model.theme.ThemeDownloadException
import com.phamthang.launcher.domain.model.theme.ThemeItem
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.CustomAppIconRepository
import com.phamthang.launcher.domain.repository.ThemeCatalogRepository
import com.phamthang.launcher.platform.icon.IconPackAppMatcher
import com.phamthang.launcher.platform.icon.IconProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ChooseAppIconVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val appRepository: AppRepository = mockk()
    private val catalogRepository: ThemeCatalogRepository = mockk()
    private val customAppIconRepository: CustomAppIconRepository = mockk()
    private val iconPackAppMatcher: IconPackAppMatcher = mockk()
    private val iconProvider: IconProvider = mockk()

    private val appsFlow = MutableStateFlow<List<LauncherApp>>(emptyList())
    private val customIconsFlow = MutableStateFlow<Map<String, String>>(emptyMap())

    private fun createViewModel(appKey: String): ChooseAppIconVM {
        every { appRepository.observeApps() } returns appsFlow
        every { customAppIconRepository.customIcons } returns customIconsFlow
        coEvery { customAppIconRepository.awaitLoaded() } returns Unit
        return ChooseAppIconVM(
            savedStateHandle = SavedStateHandle(mapOf(ChooseAppIconActivity.EXTRA_APP_KEY to appKey)),
            appRepository = appRepository,
            catalogRepository = catalogRepository,
            customAppIconRepository = customAppIconRepository,
            iconPackAppMatcher = iconPackAppMatcher,
            iconProvider = iconProvider,
            defaultDispatcher = mainDispatcherRule.dispatcher,
        )
    }

    @Test
    fun appMissing_emitsAppNotFoundWithoutLoadingCatalog() = runTest {
        appsFlow.value = emptyList()

        val vm = createViewModel("com.missing/Main")
        vm.events.test {
            advanceUntilIdle()
            assertEquals(ChooseAppIconEvent.AppNotFound, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 0) { catalogRepository.getCatalog(any()) }
    }

    @Test
    fun init_loadsThemedAndDefaultOptionsWhenCustomIconIsActive() = runTest {
        val app = LauncherApp("com.phone/Main", "com.phone", "Main", "Phone", category = 0)
        val currentBitmap: Bitmap = mockk()
        val defaultBitmap: Bitmap = mockk()
        val serverTheme = ThemeItem(
            id = "t1",
            name = "Theme 1",
            categoryId = "cat",
            version = 2,
            thumbnail = "https://example.com/t.png",
            wallpaper = null,
            iconPack = IconPackItem(
                themeId = "t1",
                name = "Icons",
                categoryId = "cat",
                baseUrl = null,
                icons = mapOf(
                    IconSlot.MAIL to "https://example.com/mail.png",
                    IconSlot.PHONE to "https://example.com/phone.png",
                ),
            ),
            widgetSet = null,
        )
        appsFlow.value = listOf(app)
        customIconsFlow.value = mapOf(app.key to "custom_1")
        coEvery { iconProvider.load(app) } returns currentBitmap
        coEvery { iconProvider.loadDefault(app) } returns defaultBitmap
        coEvery { catalogRepository.getCatalog(any()) } returns Result.success(
            ThemeCatalog(emptyList(), listOf(serverTheme)),
        )
        every { iconPackAppMatcher.match(app) } returns IconSlot.PHONE

        val vm = createViewModel(app.key)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("Phone", state.appLabel)
        assertSame(currentBitmap, state.currentIcon)
        assertFalse(state.isLoading)
        assertFalse(state.isCatalogMissing)
        assertEquals(3, state.options.size)
        assertSame(defaultBitmap, (state.options[0] as IconOption.Default).icon)
        // Matched slot (PHONE) is placed ahead of unmatched slot (MAIL).
        assertEquals(IconSlot.PHONE, (state.options[1] as IconOption.Themed).choice.slot)
        assertEquals(IconSlot.MAIL, (state.options[2] as IconOption.Themed).choice.slot)
    }

    @Test
    fun catalogFailure_fallsBackToBundledIconsAndFlagsCatalogMissing_thenRetryRecovers() = runTest {
        val app = LauncherApp("com.app/Main", "com.app", "Main", "App", category = 0)
        val bitmap: Bitmap = mockk()
        appsFlow.value = listOf(app)
        customIconsFlow.value = emptyMap()
        coEvery { iconProvider.load(app) } returns bitmap
        every { iconPackAppMatcher.match(app) } returns null
        coEvery { catalogRepository.getCatalog(any()) } returnsMany listOf(
            Result.failure(IOException("offline")),
            Result.success(ThemeCatalog(emptyList(), listOf(BundledTheme.item))),
        )

        val vm = createViewModel(app.key)
        advanceUntilIdle()

        val fallback = vm.uiState.value
        assertTrue(fallback.isCatalogMissing)
        assertFalse(fallback.isLoading)
        assertTrue(fallback.options.none { it is IconOption.Default })
        assertTrue(fallback.options.isNotEmpty())
        assertTrue(fallback.options.all { (it as IconOption.Themed).choice.themeId == BundledTheme.ID })

        vm.retry()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isCatalogMissing)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun apply_themedSuccessAndFailureAndDefaultResetEmitExpectedEvents() = runTest {
        val app = LauncherApp("com.app/Main", "com.app", "Main", "App", category = 0)
        val bitmap: Bitmap = mockk()
        val choice = IconChoice("t1", 1, IconSlot.PHONE, "https://example.com/phone.png")
        appsFlow.value = listOf(app)
        coEvery { iconProvider.load(app) } returns bitmap
        coEvery { catalogRepository.getCatalog(any()) } returns Result.success(ThemeCatalog(emptyList(), emptyList()))
        every { iconPackAppMatcher.match(app) } returns IconSlot.PHONE

        coEvery { customAppIconRepository.setIcon(app.key, choice, any()) } returnsMany listOf(
            Result.success(Unit),
            Result.failure(ThemeDownloadException(IOException("net"))),
            Result.failure(IllegalStateException("disk")),
        )
        coEvery { customAppIconRepository.reset(app.key) } returns Result.success(Unit)

        val vm = createViewModel(app.key)
        advanceUntilIdle()

        vm.events.test {
            // No selection -> no-op
            vm.apply()
            advanceUntilIdle()
            expectNoEvents()

            vm.select(IconOption.Themed(choice))
            vm.apply()
            advanceUntilIdle()
            assertEquals(ChooseAppIconEvent.Applied, awaitItem())
            assertNull(vm.uiState.value.applyProgress)

            vm.apply()
            advanceUntilIdle()
            assertEquals(ChooseAppIconEvent.ShowMessage(R.string.change_app_icon_download_failed), awaitItem())
            assertNull(vm.uiState.value.applyProgress)

            vm.apply()
            advanceUntilIdle()
            assertEquals(ChooseAppIconEvent.ShowMessage(R.string.theme_apply_failed), awaitItem())
            assertNull(vm.uiState.value.applyProgress)

            vm.select(IconOption.Default(bitmap))
            vm.apply()
            advanceUntilIdle()
            assertEquals(ChooseAppIconEvent.Applied, awaitItem())
            assertNull(vm.uiState.value.applyProgress)
            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 1) { customAppIconRepository.reset(app.key) }
    }

    @Test
    fun cancelApply_cancelsInFlightApplyBlocksSelectDuringProgressAndClearsProgress() = runTest {
        val app = LauncherApp("com.app/Main", "com.app", "Main", "App", category = 0)
        val bitmap: Bitmap = mockk()
        val firstChoice = IconChoice("t1", 1, IconSlot.PHONE, "https://example.com/1.png")
        val secondChoice = IconChoice("t1", 1, IconSlot.MAIL, "https://example.com/2.png")
        appsFlow.value = listOf(app)
        coEvery { iconProvider.load(app) } returns bitmap
        coEvery { catalogRepository.getCatalog(any()) } returns Result.success(ThemeCatalog(emptyList(), emptyList()))
        every { iconPackAppMatcher.match(app) } returns null
        coEvery { customAppIconRepository.setIcon(app.key, firstChoice, any()) } coAnswers { awaitCancellation() }

        val vm = createViewModel(app.key)
        advanceUntilIdle()

        val firstOption = IconOption.Themed(firstChoice)
        vm.select(firstOption)
        vm.apply()
        runCurrent()
        assertEquals(0, vm.uiState.value.applyProgress)

        vm.select(IconOption.Themed(secondChoice))
        assertEquals(firstOption, vm.uiState.value.selected)

        vm.cancelApply()
        advanceUntilIdle()
        assertNull(vm.uiState.value.applyProgress)
        coVerify(exactly = 1) { customAppIconRepository.setIcon(app.key, firstChoice, any()) }
    }
}
