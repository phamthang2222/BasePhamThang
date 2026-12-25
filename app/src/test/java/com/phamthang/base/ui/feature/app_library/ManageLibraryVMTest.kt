package com.phamthang.base.ui.feature.app_library

import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.model.library.BUILT_IN_FOLDER_CATEGORIES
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ManageLibraryVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val appRepository: AppRepository = mockk()
    private val appLibraryRepository: AppLibraryRepository = mockk()
    private val iconProvider: IconProvider = mockk()

    private val appsFlow = MutableStateFlow<List<LauncherApp>>(emptyList())
    private val configFlow = MutableStateFlow(AppLibraryConfig())

    private fun createViewModel(): ManageLibraryVM {
        every { appRepository.observeApps() } returns appsFlow
        every { appLibraryRepository.config } returns configFlow
        return ManageLibraryVM(
            appRepository = appRepository,
            appLibraryRepository = appLibraryRepository,
            iconProvider = iconProvider,
        )
    }

    @Test
    fun uiState_transitionsFromLoadingToReadyWithAccurateCountsAppsInFolderAndTargetFor() = runTest {
        val customFolder = CustomLibraryFolder("f1", "Finance")
        val customRef = customFolderRef("f1")
        val socialApp = LauncherApp("com.s/Main", "com.s", "Main", "Social", category = 4) // SOCIAL
        val gameApp = LauncherApp("com.g/Main", "com.g", "Main", "Game", category = 0) // GAMES
        val movedApp = LauncherApp("com.m/Main", "com.m", "Main", "Maps", category = 6) // MAPS -> override to custom
        val orphanApp = LauncherApp("com.o/Main", "com.o", "Main", "Orphan", category = 1) // AUDIO -> stale custom ref

        appsFlow.value = listOf(socialApp, gameApp, movedApp, orphanApp)
        configFlow.value = AppLibraryConfig(
            customFolders = listOf(customFolder),
            appFolderOverrides = mapOf(
                movedApp.key to customRef,
                gameApp.key to LibraryCategory.SOCIAL.name,
                orphanApp.key to customFolderRef("gone"),
            ),
        )

        val vm = createViewModel()
        assertEquals(ManageLibraryUiState.Loading, vm.uiState.value)
        assertEquals(emptySet<String>(), vm.appsInFolder(customRef))

        advanceUntilIdle()

        val ready = vm.uiState.value as ManageLibraryUiState.Ready
        assertEquals(1 + BUILT_IN_FOLDER_CATEGORIES.size, ready.folders.size)
        val firstRow = ready.folders.first()
        assertEquals(customRef, firstRow.folderRef)
        assertEquals("Finance", firstRow.customTitle)
        assertEquals(1, firstRow.appCount)
        assertTrue(firstRow.showDivider)
        assertFalse(ready.folders.last().showDivider)

        val byRef = ready.folders.associateBy { it.folderRef }
        assertEquals(2, byRef[LibraryCategory.SOCIAL.name]?.appCount)
        assertEquals(0, byRef[LibraryCategory.GAMES.name]?.appCount)
        assertEquals(1, byRef[LibraryCategory.AUDIO.name]?.appCount)

        assertEquals(setOf(movedApp.key), vm.appsInFolder(customRef))
        assertEquals(setOf(socialApp.key, gameApp.key), vm.appsInFolder(LibraryCategory.SOCIAL.name))
        assertEquals(setOf(orphanApp.key), vm.appsInFolder(LibraryCategory.AUDIO.name))

        val customTarget = vm.targetFor(firstRow)
        assertEquals(customFolder, customTarget?.customFolder)
        assertNull(customTarget?.builtInCategory)

        val socialRow = byRef.getValue(LibraryCategory.SOCIAL.name)
        val builtInTarget = vm.targetFor(socialRow)
        assertNull(builtInTarget?.customFolder)
        assertEquals(LibraryCategory.SOCIAL, builtInTarget?.builtInCategory)
        assertEquals(LibraryCategory.SOCIAL.appTitleRes, builtInTarget?.titleRes)
    }

    @Test
    fun folderMutations_delegateToRepositoryAndEmitSaveFailedOnError() = runTest {
        val appA = LauncherApp("com.a/Main", "com.a", "Main", "A", category = 0)
        val appB = LauncherApp("com.b/Main", "com.b", "Main", "B", category = 4)
        appsFlow.value = listOf(appA, appB)

        val reserved = setOf("Social")
        coEvery {
            appLibraryRepository.createFolder("Work", reserved)
        } returns Result.failure(IllegalArgumentException("duplicate"))
        coEvery {
            appLibraryRepository.renameFolder("f1", "Office", reserved)
        } returns Result.failure(IllegalArgumentException("invalid"))
        coEvery {
            appLibraryRepository.deleteFolder("f1")
        } returns Result.failure(RuntimeException("io"))
        coEvery {
            appLibraryRepository.setFolderApps(LibraryCategory.GAMES.name, setOf(appB.key), setOf(appA.key, appB.key))
        } returns Result.failure(RuntimeException("io"))

        val vm = createViewModel()
        advanceUntilIdle()

        vm.saveFailed.test {
            vm.createFolder("Work", reserved)
            advanceUntilIdle()
            assertEquals(Unit, awaitItem())

            vm.renameFolder("f1", "Office", reserved)
            advanceUntilIdle()
            assertEquals(Unit, awaitItem())

            vm.deleteFolder("f1")
            advanceUntilIdle()
            assertEquals(Unit, awaitItem())

            vm.setFolderApps(LibraryCategory.GAMES.name, setOf(appB.key))
            advanceUntilIdle()
            assertEquals(Unit, awaitItem())

            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 1) { appLibraryRepository.createFolder("Work", reserved) }
        coVerify(exactly = 1) { appLibraryRepository.renameFolder("f1", "Office", reserved) }
        coVerify(exactly = 1) { appLibraryRepository.deleteFolder("f1") }
        coVerify(exactly = 1) {
            appLibraryRepository.setFolderApps(LibraryCategory.GAMES.name, setOf(appB.key), setOf(appA.key, appB.key))
        }
    }
}
