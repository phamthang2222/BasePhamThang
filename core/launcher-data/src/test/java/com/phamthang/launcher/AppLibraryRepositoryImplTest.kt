package com.phamthang.launcher

import android.content.Context
import com.google.gson.Gson
import com.phamthang.launcher.common.IdGenerator
import com.phamthang.launcher.data.repository.AppLibraryRepositoryImpl
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.library.LibraryCategory
import com.phamthang.launcher.domain.model.library.customFolderRef
import io.mockk.every
import io.mockk.mockk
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppLibraryRepositoryImplTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var prefs: FakeSharedPreferences
    private lateinit var context: Context
    private val gson = Gson()
    private var nextId = 1
    private val idGenerator = object : IdGenerator {
        override fun newId(): String = "f${nextId++}"
    }

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        nextId = 1
        context = mockk {
            every { getSharedPreferences(AppLibraryRepositoryImpl.PREFS_NAME, Context.MODE_PRIVATE) } returns prefs
        }
    }

    private fun TestScope.newRepo(): Pair<AppLibraryRepositoryImpl, CoroutineScope> {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val appScope = CoroutineScope(SupervisorJob() + dispatcher)
        return AppLibraryRepositoryImpl(context, gson, idGenerator, appScope, dispatcher) to appScope
    }

    private fun seedJson(json: String) {
        prefs.edit().putString(KEY_CONFIG, json).commit()
        prefs.resetCounters()
    }

    @Test
    fun createFolderBeforeWarmup_loadsDiskFirstAndPreservesExistingFolders() = runTest {
        seedJson(
            """{"customFolders":[{"id":"existing","name":"Games"}],"appFolderOverrides":{"com.game/Main":"custom:existing"}}""",
        )
        val (repo, appScope) = newRepo()
        try {
            // Init warm-up coroutine has not executed yet on StandardTestDispatcher.
            assertEquals(AppLibraryConfig(), repo.config.value)

            val created = repo.createFolder("Work", emptySet()).getOrThrow()
            advanceUntilIdle()

            assertEquals(CustomLibraryFolder("f1", "Work"), created)
            assertEquals(
                listOf(CustomLibraryFolder("existing", "Games"), CustomLibraryFolder("f1", "Work")),
                repo.config.value.customFolders,
            )
            assertEquals(mapOf("com.game/Main" to "custom:existing"), repo.config.value.appFolderOverrides)
            assertTrue(repo.hasChanges())
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun createRenameDeleteFolder_andDuplicateValidation() = runTest {
        val (repo, appScope) = newRepo()
        try {
            val games = repo.createFolder("Games", reservedNames = setOf("System")).getOrThrow()
            assertTrue(repo.createFolder("games", emptySet()).isFailure)
            assertTrue(repo.createFolder("  system ", reservedNames = setOf("System")).isFailure)
            assertTrue(repo.createFolder("   ", emptySet()).isFailure)

            assertTrue(repo.renameFolder(games.id, "Action", emptySet()).isSuccess)
            assertEquals("Action", repo.config.value.customFolders.single().name)
            assertTrue(repo.renameFolder("missing", "Other", emptySet()).isFailure)

            val tools = repo.createFolder("Tools", emptySet()).getOrThrow()
            assertTrue(repo.renameFolder(tools.id, "action", emptySet()).isFailure)

            assertTrue(repo.setAppFolder("com.app/A", customFolderRef(games.id)).isSuccess)
            assertEquals(mapOf("com.app/A" to customFolderRef(games.id)), repo.config.value.appFolderOverrides)

            assertTrue(repo.deleteFolder(games.id).isSuccess)
            assertEquals(listOf(tools), repo.config.value.customFolders)
            assertTrue(repo.config.value.appFolderOverrides.isEmpty())
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun setAppFolder_andSetFolderApps_manageOverridesAndValidateRef() = runTest {
        val (repo, appScope) = newRepo()
        try {
            val folder = repo.createFolder("Work", emptySet()).getOrThrow()
            val ref = customFolderRef(folder.id)

            assertTrue(repo.setAppFolder("com.a/Main", "custom:unknown").isFailure)
            assertTrue(repo.setAppFolder("com.a/Main", ref).isSuccess)
            assertTrue(repo.setAppFolder("com.b/Main", LibraryCategory.SOCIAL.name).isSuccess)

            val allApps = setOf("com.a/Main", "com.b/Main", "com.c/Main")
            assertTrue(repo.setFolderApps(ref, setOf("com.c/Main"), allApps).isSuccess)
            assertEquals(
                mapOf(
                    "com.b/Main" to LibraryCategory.SOCIAL.name,
                    "com.c/Main" to ref,
                ),
                repo.config.value.appFolderOverrides,
            )

            assertTrue(repo.setAppFolder("com.b/Main", null).isSuccess)
            assertEquals(mapOf("com.c/Main" to ref), repo.config.value.appFolderOverrides)
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun resetAll_clearsPrefsAndState() = runTest {
        val (repo, appScope) = newRepo()
        try {
            val folder = repo.createFolder("Media", emptySet()).getOrThrow()
            repo.setAppFolder("com.media/Main", customFolderRef(folder.id))

            assertTrue(repo.resetAll().isSuccess)
            assertEquals(AppLibraryConfig(), repo.config.value)
            assertFalse(repo.hasChanges())
            assertTrue(prefs.all.isEmpty())
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun commitFalse_returnsFailureAndDoesNotMutateConfig() = runTest {
        val (repo, appScope) = newRepo()
        try {
            val folder = repo.createFolder("Keep", emptySet()).getOrThrow()
            val ref = customFolderRef(folder.id)
            repo.setAppFolder("com.keep/Main", ref)
            val snapshot = repo.config.value

            prefs.commitResult = false

            assertTrue(repo.createFolder("New", emptySet()).isFailure)
            assertTrue(repo.renameFolder(folder.id, "Renamed", emptySet()).isFailure)
            assertTrue(repo.deleteFolder(folder.id).isFailure)
            assertTrue(repo.setAppFolder("com.other/Main", ref).isFailure)
            assertTrue(repo.setFolderApps(ref, emptySet(), setOf("com.keep/Main")).isFailure)
            assertTrue(repo.resetAll().isFailure)

            assertEquals(snapshot, repo.config.value)
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun invalidFolderRefs_areFilteredOnLoad() = runTest {
        seedJson(
            """
            {
              "customFolders": [{"id":"f1","name":"Keep"}, {"id":"","name":"BadId"}, {"id":"f2","name":"  "}],
              "appFolderOverrides": {
                "com.valid/Custom": "custom:f1",
                "com.valid/BuiltIn": "SOCIAL",
                "com.bad/Deleted": "custom:deleted",
                "com.bad/Unknown": "NOT_A_CATEGORY",
                "   ": "custom:f1",
                "com.bad/Null": null
              }
            }
            """.trimIndent(),
        )
        val (repo, appScope) = newRepo()
        try {
            advanceUntilIdle()
            assertEquals(listOf(CustomLibraryFolder("f1", "Keep")), repo.config.value.customFolders)
            assertEquals(
                mapOf(
                    "com.valid/Custom" to "custom:f1",
                    "com.valid/BuiltIn" to "SOCIAL",
                ),
                repo.config.value.appFolderOverrides,
            )
        } finally {
            appScope.cancel()
        }
    }

    private companion object {
        const val KEY_CONFIG = "config_json"
    }
}
