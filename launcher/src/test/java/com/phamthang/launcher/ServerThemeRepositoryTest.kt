package com.phamthang.launcher

import com.phamthang.launcher.data.theme.ThemeApi
import com.phamthang.launcher.data.theme.ThemeCategoryDto
import com.phamthang.launcher.data.theme.ThemeDto
import com.phamthang.launcher.data.theme.ThemeJsonCache
import com.phamthang.launcher.data.theme.ThemeWallpaperDto
import com.phamthang.launcher.theme.server.ServerThemeRepositoryImpl
import com.phamthang.launcher.theme.server.ThemeCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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

    @Before
    fun setUp() {
        cacheFile = File(folder.root, "theme/catalog.json")
    }

    /** Mỗi lần gọi là một repository mới, giống như mở lại app. */
    private fun newRepository() = ServerThemeRepositoryImpl(api, ThemeJsonCache(cacheFile))

    private fun ids(result: Result<ThemeCatalog>) = result.getOrThrow().themes.map { it.id }

    @Test
    fun success_isKeptInMemory_untilForceRefresh() = runBlocking {
        val repository = newRepository()
        api.respond = { listOf(category("one")) }
        assertEquals(listOf("one"), ids(repository.getCatalog()))

        api.respond = { listOf(category("two")) }
        assertEquals(listOf("one"), ids(repository.getCatalog()))
        assertEquals(1, api.calls)
        assertEquals(listOf("two"), ids(repository.getCatalog(forceRefresh = true)))
    }

    @Test
    fun offlineAfterRestart_usesSavedCopy_thenRetriesNetwork() = runBlocking {
        api.respond = { listOf(category("one")) }
        newRepository().getCatalog()

        val repository = newRepository()
        api.respond = { throw IOException("offline") }
        assertEquals(listOf("one"), ids(repository.getCatalog()))

        api.respond = { listOf(category("two")) }
        assertEquals(listOf("two"), ids(repository.getCatalog()))
    }

    @Test
    fun offlineWithoutSavedCopy_returnsFailure() = runBlocking {
        api.respond = { throw IOException("offline") }
        assertTrue(newRepository().getCatalog().exceptionOrNull() is IOException)
    }

    @Test
    fun emptyResponse_doesNotReplaceSavedCopy() = runBlocking {
        api.respond = { listOf(category("one")) }
        newRepository().getCatalog()

        api.respond = { emptyList() }
        assertEquals(listOf("one"), ids(newRepository().getCatalog()))
        assertEquals(listOf("one"), ids(newRepository().getCatalog()))
    }

    @Test
    fun brokenSavedCopy_isTreatedAsMissing() = runBlocking {
        cacheFile.parentFile?.mkdirs()
        cacheFile.writeText("[{ broken")
        api.respond = { throw IOException("offline") }
        assertTrue(newRepository().getCatalog().isFailure)
    }

    @Test
    fun parallelRequests_callServerOnce() = runBlocking {
        api.respond = {
            delay(50)
            listOf(category("one"))
        }
        val repository = newRepository()
        List(4) { async { repository.getCatalog() } }.awaitAll()
        assertEquals(1, api.calls)
    }

    @Test
    fun cancellation_isRethrown_notReportedAsError() {
        api.respond = { throw CancellationException("closed") }
        assertThrows(CancellationException::class.java) {
            runBlocking { newRepository().getCatalog() }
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
