package com.phamthang.base.ui.feature.hidden_apps

import android.graphics.Bitmap
import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.HiddenAppsRepository
import com.phamthang.launcher.platform.icon.IconProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HiddenAppsVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val appRepository: AppRepository = mockk()
    private val hiddenAppsRepository: HiddenAppsRepository = mockk()
    private val iconProvider: IconProvider = mockk()

    private val appsFlow = MutableStateFlow<List<LauncherApp>>(emptyList())
    private val hiddenKeysFlow = MutableStateFlow<Set<String>>(emptySet())

    private fun createViewModel(): HiddenAppsVM {
        every { appRepository.observeApps() } returns appsFlow
        every { hiddenAppsRepository.hiddenKeys } returns hiddenKeysFlow
        return HiddenAppsVM(
            appRepository = appRepository,
            hiddenAppsRepository = hiddenAppsRepository,
            iconProvider = iconProvider,
        )
    }

    @Test
    fun uiState_transitionsFromLoadingToReadyAndFiltersOnlyHiddenInstalledApps() = runTest {
        val visibleApp = LauncherApp("com.visible/Main", "com.visible", "Main", "Visible", category = 0)
        val hiddenApp = LauncherApp("com.hidden/Main", "com.hidden", "Main", "Hidden", category = 0)
        appsFlow.value = listOf(visibleApp, hiddenApp)
        hiddenKeysFlow.value = setOf(hiddenApp.key, "com.uninstalled/Main")

        val vm = createViewModel()
        assertEquals(HiddenAppsUiState.Loading, vm.uiState.value)

        advanceUntilIdle()
        assertEquals(HiddenAppsUiState.Ready(listOf(hiddenApp)), vm.uiState.value)

        hiddenKeysFlow.value = emptySet()
        advanceUntilIdle()
        assertEquals(HiddenAppsUiState.Ready(emptyList()), vm.uiState.value)
    }

    @Test
    fun unhide_failureEmitsSaveFailed() = runTest {
        val hiddenApp = LauncherApp("com.hidden/Main", "com.hidden", "Main", "Hidden", category = 0)
        coEvery { hiddenAppsRepository.unhide(hiddenApp.key) } returns Result.failure(RuntimeException("prefs"))

        val vm = createViewModel()
        advanceUntilIdle()

        vm.saveFailed.test {
            vm.unhide(hiddenApp)
            advanceUntilIdle()

            assertEquals(Unit, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { hiddenAppsRepository.unhide(hiddenApp.key) }
    }

    @Test
    fun iconMethods_delegateToIconProvider() = runTest {
        val app = LauncherApp("com.a/Main", "com.a", "Main", "A", category = 0)
        val bitmap: Bitmap = mockk()
        every { iconProvider.getCached(app.key) } returns bitmap
        coEvery { iconProvider.load(app) } returns bitmap

        val vm = createViewModel()
        assertSame(bitmap, vm.cachedIcon(app))
        assertSame(bitmap, vm.loadIcon(app))
    }
}
