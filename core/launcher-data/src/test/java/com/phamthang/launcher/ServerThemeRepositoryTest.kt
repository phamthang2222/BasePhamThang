package com.phamthang.launcher

import com.google.gson.Gson
import com.phamthang.launcher.data.remote.theme.ThemeApi
import com.phamthang.launcher.data.remote.theme.ThemeCategoryDto
import com.phamthang.launcher.data.remote.theme.ThemeDto
import com.phamthang.launcher.data.local.file.ThemeJsonCache
import com.phamthang.launcher.data.remote.theme.ThemeWallpaperDto
import com.phamthang.launcher.data.repository.ServerThemeRepositoryImpl
import com.phamthang.launcher.domain.model.theme.ThemeCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class ServerThemeRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var cacheFile: File
    private val api = FakeThemeApi()
    private val gson = Gson()

    @Before
    fun setUp() {
        cacheFile = File(folder.root, "theme/catalog.json")
    }

    /** Mỗi lần gọi là một repository mới, giống như mở lại app. */
    private fun newRepository() = ServerThemeRepositoryImpl(api, ThemeJsonCache(cacheFile, gson))

    private fun ids(result: Result<ThemeCatalog>) = result.getOrThrow().themes.map { it.id }

    @Test
    fun success_isKeptInMemory_untilForceRefresh() = runTest {
        val repository = newRepository()
        api.respond = { listOf(category("one")) }
        assertEquals(listOf("one"), ids(repository.getCatalog()))

        api.respond = { listOf(category("two")) }
        assertEquals(listOf("one"), ids(repository.getCatalog()))
        assertEquals(1, api.calls)
        assertEquals(listOf("two"), ids(repository.getCatalog(forceRefresh = true)))
    }

    @Test
    fun offlineAfterRestart_usesSavedCopy_thenRetriesNetwork() = runTest {
        api.respond = { listOf(category("one")) }
        newRepository().getCatalog()

        val repository = newRepository()
        api.respond = { throw IOException("offline") }
        assertEquals(listOf("one"), ids(repository.getCatalog()))

        api.respond = { listOf(category("two")) }
        assertEquals(listOf("two"), ids(repository.getCatalog()))
    }

    @Test
    fun offlineWithoutSavedCopy_returnsFailure() = runTest {
        api.respond = { throw IOException("offline") }
        assertTrue(newRepository().getCatalog().exceptionOrNull() is IOException)
    }

    @Test
    fun emptyResponse_doesNotReplaceSavedCopy() = runTest {
        api.respond = { listOf(category("one")) }
        newRepository().getCatalog()

        api.respond = { emptyList() }
        assertEquals(listOf("one"), ids(newRepository().getCatalog()))
        assertEquals(listOf("one"), ids(newRepository().getCatalog()))
    }

    @Test
    fun brokenSavedCopy_isTreatedAsMissing() = runTest {
        cacheFile.parentFile?.mkdirs()
        cacheFile.writeText("[{ broken")
        api.respond = { throw IOException("offline") }
        assertTrue(newRepository().getCatalog().isFailure)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun parallelRequests_callServerOnce() = runTest {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        api.respond = {
            started.complete(Unit)
            gate.await()
            listOf(category("one"))
        }
        val repository = newRepository()
        val requests = List(4) { async { repository.getCatalog() } }
        started.await()
        runCurrent()
        gate.complete(Unit)
        val results = requests.awaitAll()
        assertEquals(1, api.calls)
        assertTrue(results.all { ids(it) == listOf("one") })
    }

    @Test
    fun cancellation_isRethrown_notReportedAsError() = runTest {
        api.respond = { throw CancellationException("closed") }
        try {
            newRepository().getCatalog()
            fail("Expected CancellationException")
        } catch (_: CancellationException) {
            // Expected cancellation propagation.
        }
    }

    private fun category(themeId: String) = ThemeCategoryDto(
        id = "cute",
        name = "Cute",
        themes = listOf(
            ThemeDto(id = themeId, name = themeId, wallpaper = ThemeWallpaperDto(url = "http://s/$themeId.webp")),
        ),
    )

    /** Server giả: trả lời theo [respond] và đếm số lần bị gọi. */
    private class FakeThemeApi : ThemeApi {
        var calls = 0
        var respond: suspend () -> List<ThemeCategoryDto?> = { emptyList() }

        override suspend fun getThemes(): List<ThemeCategoryDto?> {
            calls++
            return respond()
        }

        override suspend fun downloadImage(url: String): ResponseBody = throw IOException("not used")
    }
}
