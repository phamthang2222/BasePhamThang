package com.phamthang.base.ui.feature.app_library

import android.graphics.Bitmap
import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.library.LibraryCategory
import com.phamthang.launcher.domain.model.library.customFolderRef
import com.phamthang.launcher.domain.repository.AppLibraryRepository
import com.phamthang.launcher.domain.repository.AppRepository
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppLibraryVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val appRepository: AppRepository = mockk()
    private val appLibraryRepository: AppLibraryRepository = mockk()
    private val iconProvider: IconProvider = mockk()

    private val appsFlow = MutableStateFlow<List<LauncherApp>>(emptyList())
    private val configFlow = MutableStateFlow(AppLibraryConfig())

    private fun createViewModel(): AppLibraryVM {
        every { appRepository.observeApps() } returns appsFlow
        every { appLibraryRepository.config } returns configFlow
        return AppLibraryVM(
            appRepository = appRepository,
            appLibraryRepository = appLibraryRepository,
            iconProvider = iconProvider,
        )
    }

    @Test
    fun uiState_transitionsFromLoadingToReadyWithCustomAndBuiltInOverrides() = runTest {
        val socialApp = LauncherApp("com.social/Main", "com.social", "Main", "Chat", category = 4) // SOCIAL
        val gameApp = LauncherApp("com.game/Main", "com.game", "Main", "Chess", category = 0) // GAMES
        val otherApp = LauncherApp("com.other/Main", "com.other", "Main", "Tool", category = -1) // OTHER
        val workFolder = CustomLibraryFolder("f1", "Work")

        appsFlow.value = listOf(socialApp, gameApp, otherApp)
        configFlow.value = AppLibraryConfig(
            customFolders = listOf(workFolder),
            appFolderOverrides = mapOf(
                socialApp.key to customFolderRef("f1"),
                gameApp.key to LibraryCategory.PRODUCTIVITY.name,
                otherApp.key to customFolderRef("deleted"),
            ),
        )

        val vm = createViewModel()
        assertEquals(AppLibraryUiState.Loading, vm.uiState.value)

        advanceUntilIdle()

        val ready = vm.uiState.value as AppLibraryUiState.Ready
        assertTrue(ready.hasChanges)
        assertEquals(listOf(workFolder), ready.customFolders)
        assertEquals(3, ready.rows.size)

        val socialRow = ready.rows[0]
        assertEquals(customFolderRef("f1"), socialRow.activeFolderRef)
        assertEquals("Work", socialRow.customFolderName)
        assertEquals(LibraryCategory.SOCIAL, socialRow.defaultCategory)
        assertTrue(socialRow.showDivider)

        val gameRow = ready.rows[1]
        assertEquals(LibraryCategory.PRODUCTIVITY.name, gameRow.activeFolderRef)
        assertNull(gameRow.customFolderName)
        assertEquals(LibraryCategory.PRODUCTIVITY.appTitleRes, gameRow.categoryTitleRes)
        assertEquals(LibraryCategory.GAMES, gameRow.defaultCategory)
        assertTrue(gameRow.showDivider)

        val otherRow = ready.rows[2]
        assertNull(otherRow.activeFolderRef)
        assertNull(otherRow.customFolderName)
        assertEquals(LibraryCategory.OTHER.appTitleRes, otherRow.categoryTitleRes)
        assertFalse(otherRow.showDivider)
    }

    @Test
    fun setAppFolder_failureEmitsSaveFailed() = runTest {
        coEvery {
            appLibraryRepository.setAppFolder("com.a/Main", LibraryCategory.MAPS.name)
        } returns Result.failure(RuntimeException("write failed"))

        val vm = createViewModel()
        advanceUntilIdle()

        vm.saveFailed.test {
            vm.setAppFolder("com.a/Main", LibraryCategory.MAPS.name)
            advanceUntilIdle()

            assertEquals(Unit, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { appLibraryRepository.setAppFolder("com.a/Main", LibraryCategory.MAPS.name) }
    }

    @Test
    fun resetAll_failureEmitsSaveFailed() = runTest {
        coEvery { appLibraryRepository.resetAll() } returns Result.failure(RuntimeException("write failed"))

        val vm = createViewModel()
        advanceUntilIdle()

        vm.saveFailed.test {
            vm.resetAll()
            advanceUntilIdle()

            assertEquals(Unit, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { appLibraryRepository.resetAll() }
    }

    @Test
    fun cachedIconAndLoadIcon_delegateToIconProvider() = runTest {
        val app = LauncherApp("com.a/Main", "com.a", "Main", "A", category = 0)
        val bitmap: Bitmap = mockk()
        every { iconProvider.getCached(app.key) } returns bitmap
        coEvery { iconProvider.load(app) } returns bitmap

        val vm = createViewModel()
        assertSame(bitmap, vm.cachedIcon(app))
        assertSame(bitmap, vm.loadIcon(app))
    }
}
