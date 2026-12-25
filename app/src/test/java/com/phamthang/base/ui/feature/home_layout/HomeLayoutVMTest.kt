package com.phamthang.base.ui.feature.home_layout

import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.domain.repository.HomeLayoutRepository
import com.phamthang.launcher.domain.repository.LauncherSettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeLayoutVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settingsRepository: LauncherSettingsRepository = mockk()
    private val layoutRepository: HomeLayoutRepository = mockk()
    private val settingsFlow = MutableStateFlow(LauncherSettings())

    private fun createViewModel(): HomeLayoutVM {
        every { settingsRepository.settings } returns settingsFlow
        return HomeLayoutVM(
            settingsRepository = settingsRepository,
            layoutRepository = layoutRepository,
        )
    }

    @Test
    fun uiState_transitionsFromLoadingToReadyAndMapsFiveColumnGridToNull() = runTest {
        settingsFlow.value = LauncherSettings(
            grid = GridSize(4, 7),
            hideNavigation = false,
            autoArrange = true,
            hideAppName = true,
            flexibleTextSize = false,
            textSizePercent = 110,
        )
        val vm = createViewModel()
        assertEquals(HomeLayoutUiState.Loading, vm.uiState.value)

        advanceUntilIdle()
        assertEquals(
            HomeLayoutUiState.Ready(
                selectedGrid = HomeGridOption.GRID_4_7,
                hideNavigation = false,
                autoArrange = true,
                hideAppName = true,
                flexibleTextSize = false,
                textSizePercent = 110,
            ),
            vm.uiState.value,
        )

        settingsFlow.value = settingsFlow.value.copy(grid = GridSize(5, 6))
        advanceUntilIdle()
        assertNull((vm.uiState.value as HomeLayoutUiState.Ready).selectedGrid)
    }

    @Test
    fun toggles_invertSettingsFlagsViaRepositoryUpdate() = runTest {
        val transforms = mutableListOf<(LauncherSettings) -> LauncherSettings>()
        coEvery { settingsRepository.update(capture(transforms)) } returns Result.success(Unit)

        val vm = createViewModel()
        advanceUntilIdle()

        vm.toggleHideNavigation()
        vm.toggleAutoArrange()
        vm.toggleHideAppName()
        vm.toggleFlexibleTextSize()
        advanceUntilIdle()

        val initial = LauncherSettings(
            hideNavigation = true,
            autoArrange = false,
            hideAppName = false,
            flexibleTextSize = true,
        )
        assertEquals(4, transforms.size)
        assertEquals(false, transforms[0](initial).hideNavigation)
        assertEquals(true, transforms[1](initial).autoArrange)
        assertEquals(true, transforms[2](initial).hideAppName)
        assertEquals(false, transforms[3](initial).flexibleTextSize)
    }

    @Test
    fun setTextSizePercent_clampsToMinAndMaxBounds() = runTest {
        val transforms = mutableListOf<(LauncherSettings) -> LauncherSettings>()
        coEvery { settingsRepository.update(capture(transforms)) } returns Result.success(Unit)

        val vm = createViewModel()
        advanceUntilIdle()

        vm.setTextSizePercent(50)
        vm.setTextSizePercent(105)
        vm.setTextSizePercent(200)
        advanceUntilIdle()

        val base = LauncherSettings()
        assertEquals(HomeLayoutVM.MIN_TEXT_SIZE_PERCENT, transforms[0](base).textSizePercent)
        assertEquals(105, transforms[1](base).textSizePercent)
        assertEquals(HomeLayoutVM.MAX_TEXT_SIZE_PERCENT, transforms[2](base).textSizePercent)
    }

    @Test
    fun selectGridAndUpdate_delegateAndEmitSaveFailedOnError() = runTest {
        coEvery { layoutRepository.changeGrid(HomeGridOption.GRID_4_5.gridSize) } returns Result.failure(RuntimeException("db"))
        coEvery { settingsRepository.update(any()) } returns Result.failure(RuntimeException("prefs"))

        val vm = createViewModel()
        advanceUntilIdle()

        vm.saveFailed.test {
            vm.selectGrid(HomeGridOption.GRID_4_5)
            advanceUntilIdle()
            assertEquals(Unit, awaitItem())

            vm.toggleAutoArrange()
            advanceUntilIdle()
            assertEquals(Unit, awaitItem())

            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 1) { layoutRepository.changeGrid(GridSize(4, 5)) }
        coVerify(exactly = 1) { settingsRepository.update(any()) }
    }
}
