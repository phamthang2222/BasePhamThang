package com.phamthang.launcher

import android.content.Context
import com.phamthang.launcher.common.IdGenerator
import com.phamthang.launcher.data.remote.theme.DownloadGroup
import com.phamthang.launcher.data.remote.theme.ThemeDownloader
import com.phamthang.launcher.data.repository.CustomAppIconRepositoryImpl
import com.phamthang.launcher.domain.model.theme.IconChoice
import com.phamthang.launcher.domain.model.theme.IconSlot
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CustomAppIconRepositoryImplTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var prefs: FakeSharedPreferences
    private lateinit var context: Context
    private lateinit var downloader: ThemeDownloader
    private var nextId = 1
    private val idGenerator = object : IdGenerator {
        override fun newId(): String = "icon_${nextId++}"
    }

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        nextId = 1
        context = mockk {
            every { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) } returns prefs
            every { filesDir } returns tempFolder.root
        }
        downloader = mockk()
    }

    private fun TestScope.newRepo(): Pair<CustomAppIconRepositoryImpl, CoroutineScope> {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val appScope = CoroutineScope(SupervisorJob() + dispatcher)
        return CustomAppIconRepositoryImpl(context, downloader, idGenerator, appScope, dispatcher) to appScope
    }

    private fun choice(url: String = "https://cdn.example/icon.png") = IconChoice(
        themeId = "theme1",
        version = 1,
        slot = IconSlot.MAIL,
        url = url,
    )

    private fun writeFakeIcon(group: DownloadGroup) {
        group.dir.mkdirs()
        group.files.keys.forEach { name ->
            File(group.dir, name).writeBytes(byteArrayOf(1, 2, 3))
        }
    }

    @Test
    fun setIcon_downloadsIconAndDeletesReplacedIconDir() = runTest {
        coEvery { downloader.download(any(), any()) } answers {
            val groups = firstArg<List<DownloadGroup>>()
            groups.forEach(::writeFakeIcon)
        }
        val (repo, appScope) = newRepo()
        try {
            assertTrue(repo.setIcon("com.app/Main", choice("https://cdn.example/1.png")).isSuccess)
            val firstDir = repo.iconFile("icon_1").parentFile
            assertEquals("icon_1", repo.customIcons.value["com.app/Main"])
            assertEquals(true, firstDir?.exists())

            assertTrue(repo.setIcon("com.app/Main", choice("https://cdn.example/2.png")).isSuccess)
            val secondFile = repo.iconFile("icon_2")
            assertEquals("icon_2", repo.customIcons.value["com.app/Main"])
            assertTrue(secondFile.isFile)
            assertEquals(false, firstDir?.exists())
            assertEquals("icon_2", prefs.getString("com.app/Main", null))
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun setIcon_downloadError_discardsFolderAndPreservesPrevious() = runTest {
        coEvery { downloader.download(any(), any()) } answers {
            val group = firstArg<List<DownloadGroup>>().single()
            writeFakeIcon(group)
            if (group.dir.name == "icon_2") throw IOException("download failed")
        }
        val (repo, appScope) = newRepo()
        try {
            assertTrue(repo.setIcon("com.app/Main", choice("https://cdn.example/1.png")).isSuccess)
            val failedResult = repo.setIcon("com.app/Main", choice("https://cdn.example/2.png"))

            assertTrue(failedResult.isFailure)
            assertEquals("icon_1", repo.customIcons.value["com.app/Main"])
            assertTrue(repo.iconFile("icon_1").isFile)
            assertEquals(false, repo.iconFile("icon_2").parentFile?.exists())
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun setIcon_cancellationException_discardsFolderAndRethrows() = runTest {
        coEvery { downloader.download(any(), any()) } answers {
            val group = firstArg<List<DownloadGroup>>().single()
            writeFakeIcon(group)
            throw CancellationException("aborted")
        }
        val (repo, appScope) = newRepo()
        try {
            try {
                repo.setIcon("com.app/Main", choice())
                fail("Expected CancellationException")
            } catch (_: CancellationException) {
                // Expected cancellation propagation.
            }
            assertTrue(repo.customIcons.value.isEmpty())
            assertEquals(false, repo.iconFile("icon_1").parentFile?.exists())
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun resetAndResetAll_deleteDirectoriesAndClearPrefs() = runTest {
        coEvery { downloader.download(any(), any()) } answers {
            firstArg<List<DownloadGroup>>().forEach(::writeFakeIcon)
        }
        val (repo, appScope) = newRepo()
        try {
            repo.setIcon("com.a/Main", choice())
            repo.setIcon("com.b/Main", choice())
            repo.setIcon("com.c/Main", choice())

            assertTrue(repo.reset("com.a/Main").isSuccess)
            assertEquals(false, repo.iconFile("icon_1").parentFile?.exists())
            assertFalse(prefs.contains("com.a/Main"))
            assertTrue(repo.iconFile("icon_2").isFile)

            assertTrue(repo.resetAll().isSuccess)
            assertTrue(repo.customIcons.value.isEmpty())
            assertTrue(prefs.all.isEmpty())
            assertEquals(false, repo.iconFile("icon_2").parentFile?.exists())
            assertEquals(false, repo.iconFile("icon_3").parentFile?.exists())
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun awaitLoaded_skipsEntriesWhoseImageFileIsMissing() = runTest {
        val existingDir = File(tempFolder.root, "theme/custom_icons/present")
        existingDir.mkdirs()
        File(existingDir, "icon").writeBytes(byteArrayOf(9))
        prefs.edit()
            .putString("com.keep/Main", "present")
            .putString("com.missing/Main", "gone")
            .commit()

        val (repo, appScope) = newRepo()
        try {
            repo.awaitLoaded()
            advanceUntilIdle()
            assertEquals(mapOf("com.keep/Main" to "present"), repo.customIcons.value)
        } finally {
            appScope.cancel()
        }
    }

    private companion object {
        const val PREFS_NAME = "launcher_custom_app_icons"
    }
}
