package com.phamthang.base.ui.feature.page_transition

import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.domain.model.home.PageTransition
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
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PageTransitionVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settingsRepository: LauncherSettingsRepository = mockk()
    private val settingsFlow = MutableStateFlow(LauncherSettings(transition = PageTransition.DEFAULT))

    private fun createViewModel(): PageTransitionVM {
        every { settingsRepository.settings } returns settingsFlow
        return PageTransitionVM(settingsRepository = settingsRepository)
    }

    @Test
    fun uiState_transitionsFromLoadingToReadyAndDeduplicatesUnrelatedChanges() = runTest {
        val vm = createViewModel()

        vm.uiState.test {
            assertEquals(PageTransitionUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(PageTransitionUiState.Ready(PageTransition.DEFAULT), awaitItem())

            settingsFlow.value = settingsFlow.value.copy(hideAppName = true)
            advanceUntilIdle()
            expectNoEvents()

            settingsFlow.value = settingsFlow.value.copy(transition = PageTransition.FLIP)
            advanceUntilIdle()
            assertEquals(PageTransitionUiState.Ready(PageTransition.FLIP), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectTransition_updatesRepositoryWithChosenTransition() = runTest {
        val transforms = mutableListOf<(LauncherSettings) -> LauncherSettings>()
        coEvery { settingsRepository.update(capture(transforms)) } returns Result.success(Unit)

        val vm = createViewModel()
        advanceUntilIdle()

        vm.selectTransition(PageTransition.ZOOM_IN)
        advanceUntilIdle()

        coVerify(exactly = 1) { settingsRepository.update(any()) }
        assertEquals(PageTransition.ZOOM_IN, transforms.single()(LauncherSettings()).transition)
    }

    @Test
    fun selectTransition_failureEmitsSaveFailed() = runTest {
        coEvery { settingsRepository.update(any()) } returns Result.failure(RuntimeException("prefs"))

        val vm = createViewModel()
        advanceUntilIdle()

        vm.saveFailed.test {
            vm.selectTransition(PageTransition.FADE)
            advanceUntilIdle()

            assertEquals(Unit, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
