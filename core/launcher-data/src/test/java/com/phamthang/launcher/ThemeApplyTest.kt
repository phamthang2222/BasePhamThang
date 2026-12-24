package com.phamthang.launcher

import android.graphics.Bitmap
import android.net.Uri
import com.phamthang.launcher.data.remote.theme.ThemeApi
import com.phamthang.launcher.data.remote.theme.ThemeCategoryDto
import com.phamthang.launcher.data.local.prefs.WidgetThemeJson
import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.repository.HomeLayoutRepository
import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.domain.model.theme.NewWidgetThemes
import com.phamthang.launcher.domain.model.theme.WidgetThemeRef
import com.phamthang.launcher.data.repository.ThemeApplyRepositoryImpl
import com.phamthang.launcher.domain.model.theme.ThemeDownloadException
import com.phamthang.launcher.data.remote.theme.ThemeDownloader
import com.phamthang.launcher.data.local.file.ThemeFileStore
import com.phamthang.launcher.domain.model.theme.IconPackItem
import com.phamthang.launcher.domain.model.theme.ThemeItem
import com.phamthang.launcher.domain.model.theme.WidgetBackgroundKey
import com.phamthang.launcher.domain.model.theme.WidgetColors
import com.phamthang.launcher.domain.model.theme.WidgetSetItem
import com.phamthang.launcher.domain.repository.LauncherWallpaperRepository
import com.phamthang.launcher.domain.model.wallpaper.WallpaperPreset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/** Áp dụng theme: tải đủ ảnh mới đổi, lỗi thì giữ nguyên, widget chỉ đổi cái đang có trên Home. */
class ThemeApplyTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val api = FakeImageApi()
    private val themes = FakeThemeRepository()
    private val home = FakeHomeRepository()
    private lateinit var root: File
    private lateinit var files: ThemeFileStore
    private lateinit var repository: ThemeApplyRepositoryImpl

    @Before
    fun setUp() {
        root = File(folder.root, "downloads")
        files = ThemeFileStore(root)
        repository = ThemeApplyRepositoryImpl(ThemeDownloader(api), files, themes, UnusedWallpaperRepository, home)
    }

    @Test
    fun icons_areDownloadedBeforeBeingApplied() = runTest {
        val progress = CopyOnWriteArrayList<Int>()
        assertTrue(repository.applyIcons(theme("cat"), progress::add).isSuccess)

        assertEquals("cat", themes.state.value.activeIconPackId)
        assertNotNull(files.iconFile("cat", 1, IconSlot.MAIL))
        assertNotNull(files.iconBaseFile("cat", 1))
        assertEquals(0, progress.first())
        assertEquals(100, progress.max())
    }

    @Test
    fun oneMissingImage_keepsPreviousIcons() = runTest {
        repository.applyIcons(theme("cat")).getOrThrow()
        api.respond = { url -> if (url.endsWith("maps")) throw IOException("offline") else image() }

        val result = repository.applyIcons(theme("dog"))

        assertTrue(result.exceptionOrNull() is ThemeDownloadException)
        assertEquals("cat", themes.state.value.activeIconPackId)
        assertNotNull(files.iconFile("cat", 1, IconSlot.MAIL))
        assertFalse(files.iconDir("dog", 1).exists())
    }

    @Test
    fun htmlErrorPage_isNotAcceptedAsImage() = runTest {
        api.respond = { "<html>maintenance</html>".toResponseBody() }
        assertTrue(repository.applyIcons(theme("cat")).exceptionOrNull() is ThemeDownloadException)
        assertNull(themes.state.value.activeIconPackId)
    }

    @Test
    fun failedImage_isRetriedOnce() = runTest {
        var failures = 1
        api.respond = { if (it.endsWith("maps") && failures-- > 0) throw IOException("flaky") else image() }
        assertTrue(repository.applyIcons(theme("cat")).isSuccess)
    }

    @Test
    fun sameVersion_isNotDownloadedAgain_newVersionIs_andOldFilesAreDeleted() = runTest {
        repository.applyIcons(theme("cat")).getOrThrow()
        val firstCalls = api.urls.size
        repository.applyIcons(theme("cat")).getOrThrow()
        assertEquals(firstCalls, api.urls.size)

        repository.applyIcons(theme("cat", version = 2)).getOrThrow()
        assertEquals(firstCalls * 2, api.urls.size)
        assertFalse(files.iconDir("cat", 1).exists())
        assertEquals(2, themes.state.value.activeIconPackVersion)
    }

    @Test
    fun cancelledDownload_leavesNothingBehind() = runTest {
        val started = CompletableDeferred<Unit>()
        api.respond = {
            started.complete(Unit)
            awaitCancellation()
        }
        val job = launch { repository.applyIcons(theme("cat")) }
        started.await()
        job.cancelAndJoin()

        assertNull(themes.state.value.activeIconPackId)
        assertTrue(root.walk().none { it.isFile })
        api.respond = { image() }
        assertTrue(repository.applyIcons(theme("cat")).isSuccess)
    }

    @Test
    fun widgets_onlyChangeThoseOnHome_andNothingIsAdded() = runTest {
        home.layout = homeWith(BATTERY_KEY, "widget:weather:2", "com.app/Main")

        assertEquals(1, repository.applyWidgets(theme("cat"), WidgetKind.entries.toSet()).getOrThrow())

        assertEquals(setOf(BATTERY_KEY), themes.state.value.widgetThemes.keys)
        assertEquals(setOf(WidgetSize.SMALL), files.widgetBackgrounds("cat", 1, WidgetKind.BATTERY).keys)
        // Loại chưa có trên Home cũng được tải sẵn cho widget thêm sau này.
        assertEquals(setOf(WidgetSize.SMALL), files.widgetBackgrounds("cat", 1, WidgetKind.CLOCK).keys)
        assertEquals(0, home.writes)
    }

    @Test
    fun widgets_noneOnHome_isRememberedForNewWidgets() = runTest {
        home.layout = homeWith("com.app/Main")
        assertEquals(0, repository.applyWidgets(theme("cat"), setOf(WidgetKind.BATTERY)).getOrThrow())
        assertEquals("cat", themes.state.value.newWidgetThemes.themeFor(BATTERY_KEY)?.themeId)
        assertEquals(setOf(WidgetSize.SMALL), files.widgetBackgrounds("cat", 1, WidgetKind.BATTERY).keys)
        assertEquals(0, home.writes)
    }

    @Test
    fun bundledWidgets_resetToOriginalLook() = runTest {
        home.layout = homeWith(BATTERY_KEY)
        repository.applyWidgets(theme("cat"), setOf(WidgetKind.BATTERY)).getOrThrow()

        assertEquals(1, repository.applyWidgets(BundledTheme.item, setOf(WidgetKind.BATTERY)).getOrThrow())
        assertTrue(themes.state.value.widgetThemes.isEmpty())
        assertFalse(files.widgetDir("cat", 1, WidgetKind.BATTERY).exists())
    }

    @Test
    fun useForNewWidgets_keepsWidgetsOnHome() = runTest {
        home.layout = homeWith(BATTERY_KEY)
        repository.applyWidgets(theme("cat"), setOf(WidgetKind.BATTERY)).getOrThrow()

        repository.useForNewWidgets(theme("dog")).getOrThrow()

        assertEquals("cat", themes.state.value.widgetThemes[BATTERY_KEY]?.themeId)
        assertEquals("dog", themes.state.value.newWidgetThemes.themeFor("widget:clock:9")?.themeId)
        assertFalse(files.widgetBackgrounds("cat", 1, WidgetKind.BATTERY).isEmpty())
        assertFalse(files.widgetBackgrounds("dog", 1, WidgetKind.CLOCK).isEmpty())
    }

    @Test
    fun newWidget_prefersThemeAppliedToItsKind_thenLatestTheme() {
        val cat = WidgetThemeRef("cat", 1, COLORS)
        val dog = WidgetThemeRef("dog", 1, COLORS)
        val themes = NewWidgetThemes(byKind = mapOf(WidgetKind.BATTERY to cat), fallback = dog)

        assertEquals(cat, themes.themeFor("widget:battery:9"))
        assertEquals(dog, themes.themeFor("widget:clock:9"))
        assertNull(themes.themeFor("com.app/Main"))
        assertNull(NewWidgetThemes().themeFor("widget:clock:9"))
    }

    @Test
    fun strangeThemeId_staysInsideDownloadFolder() {
        val dir = files.iconDir("../../evil", 1).canonicalFile
        assertTrue(dir.startsWith(root.canonicalFile))
    }

    @Test
    fun widgetThemeJson_roundTrips_andIgnoresBrokenText() {
        val saved = mapOf(BATTERY_KEY to WidgetThemeRef("cat", 3, COLORS))
        assertEquals(saved, WidgetThemeJson.decode(WidgetThemeJson.encode(saved)))
        assertTrue(WidgetThemeJson.decode(null).isEmpty())
        assertTrue(WidgetThemeJson.decode("{ broken").isEmpty())
    }

    private fun homeWith(vararg keys: String) =
        HomeLayout(pages = listOf(emptyList(), keys.mapIndexed { i, key -> GridItem(key, 0, i * 2, 2, 2) }))

    private fun theme(id: String, version: Int = 1) = ThemeItem(
        id = id,
        name = id,
        categoryId = "cute",
        version = version,
        thumbnail = "http://s/$id",
        wallpaper = null,
        iconPack = IconPackItem(
            themeId = id,
            name = id,
            categoryId = "cute",
            baseUrl = "http://s/base",
            icons = mapOf(IconSlot.MAIL to "http://s/mail", IconSlot.MAPS to "http://s/maps"),
        ),
        widgetSet = WidgetSetItem(
            themeId = id,
            name = id,
            categoryId = "cute",
            colors = COLORS,
            backgrounds = listOf(WidgetKind.BATTERY, WidgetKind.CLOCK)
                .associate { WidgetBackgroundKey(it, WidgetSize.SMALL) to "http://s/$it" },
        ),
    )

    private class FakeImageApi : ThemeApi {
        val urls = CopyOnWriteArrayList<String>()
        var respond: suspend (String) -> ResponseBody = { image() }

        override suspend fun getThemes(): List<ThemeCategoryDto?> = emptyList()

        override suspend fun downloadImage(url: String): ResponseBody {
            urls += url
            return respond(url)
        }
    }

    private class FakeHomeRepository : HomeLayoutRepository {
        var layout: HomeLayout? = null
        var writes = 0
        override val layoutRevision = MutableSharedFlow<Unit>()

        override suspend fun load(): Result<HomeLayout?> = Result.success(layout)

        override suspend fun loadOrDefault(sortedKeys: List<String>, preferredDock: List<String>) = layout ?: HomeLayout()

        override suspend fun save(layout: HomeLayout) = written()

        override suspend fun changeGrid(grid: GridSize) = written()

        override suspend fun addWidget(kind: WidgetKind, size: WidgetSize, page: Int) = written()

        private fun written(): Result<Unit> {
            writes++
            return Result.success(Unit)
        }
    }

    private object UnusedWallpaperRepository : LauncherWallpaperRepository {
        override suspend fun applyPreset(preset: WallpaperPreset, screenWidth: Int, screenHeight: Int, alsoLockScreen: Boolean) =
            Result.success(Unit)

        override suspend fun applyImage(uri: Uri, screenWidth: Int, screenHeight: Int, alsoLockScreen: Boolean) =
            Result.success(Unit)

        override suspend fun applyAsset(assetPath: String, screenWidth: Int, screenHeight: Int, alsoLockScreen: Boolean) =
            Result.success(Unit)

        override suspend fun loadCurrent(maxSize: Int): Bitmap? = null
    }

    private companion object {
        const val BATTERY_KEY = "widget:battery:1"
        val COLORS = WidgetColors(primary = 1, secondary = 2, accent = 3, onAccent = 4, surface = 5)

        /** Phần đầu của một file WebP là đủ để được nhận là ảnh. */
        fun image(): ResponseBody = "RIFF0000WEBPdata".toResponseBody()
    }
}
