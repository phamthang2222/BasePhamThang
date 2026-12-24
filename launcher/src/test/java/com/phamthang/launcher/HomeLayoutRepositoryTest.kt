package com.phamthang.launcher

import com.phamthang.launcher.data.HomeItemDao
import com.phamthang.launcher.data.HomeItemEntity
import com.phamthang.launcher.model.GridItem
import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.model.LauncherSettings
import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.model.WidgetSize
import com.phamthang.launcher.repository.HomeLayoutRepositoryImpl
import com.phamthang.launcher.repository.LauncherSettingsRepository
import com.phamthang.launcher.theme.WidgetThemeRef
import com.phamthang.launcher.theme.server.WidgetColors
import com.phamthang.launcher.utils.HomeLayoutReducer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lưới và vị trí icon được lưu, đọc cùng nhau qua một repository. */
class HomeLayoutRepositoryTest {

    private val dao = FakeDao()
    private val settings = FakeSettings()
    private val themes = FakeThemeRepository()
    private val repository = HomeLayoutRepositoryImpl(dao, settings, themes)

    private val layout = HomeLayout(
        grid = GridSize(5, 7),
        pages = listOf(listOf(GridItem("a", 4, 6)), listOf(GridItem("b", 0, 0))),
        dock = listOf("c"),
        libraryOnly = setOf("d"),
    )

    @Test
    fun saveThenLoad_returnsSameLayoutIncludingGrid() = runBlocking {
        assertTrue(repository.save(layout).isSuccess)
        assertEquals(layout, repository.load().getOrThrow())
    }

    @Test
    fun loadOrDefault_usesChosenGridWhenNothingSaved() = runBlocking {
        settings.settings.value = LauncherSettings(grid = GridSize(4, 5))
        assertNull(repository.load().getOrThrow())

        val created = repository.loadOrDefault((0 until 25).map { "app$it" }, listOf("app3"))
        assertEquals(GridSize(4, 5), created.grid)
        // 2 default 2x2 widgets (8 cells) + 12 apps = 14 items on page 0.
        assertEquals(14, created.pages[0].size)
        assertEquals(listOf("app3"), created.dock)
    }

    @Test
    fun save_whenGridFails_reportsErrorButKeepsIcons() = runBlocking {
        settings.failOnSave = true
        assertTrue(repository.save(layout).isFailure)
        assertEquals(layout.pages, repository.load().getOrThrow()?.pages)
    }

    @Test
    fun changeGrid_rearrangesSavedIconsForNewGrid() = runBlocking {
        val full = repository.loadOrDefault((0 until 24).map { "app$it" }, emptyList())
        repository.save(full)

        assertTrue(repository.changeGrid(GridSize(4, 5)).isSuccess)

        val result = repository.load().getOrThrow()
        assertEquals(HomeLayoutReducer.changeGrid(full, GridSize(4, 5)), result)
        assertEquals(listOf(14, 12), result?.pages?.map { it.size })
    }

    @Test
    fun changeGrid_beforeFirstLaunch_onlyRemembersGrid() = runBlocking {
        assertTrue(repository.changeGrid(GridSize(4, 7)).isSuccess)
        assertNull(repository.load().getOrThrow())
        assertEquals(GridSize(4, 7), repository.loadOrDefault(listOf("a"), emptyList()).grid)
    }

    @Test
    fun addWidget_persistsLargeWidgetAndEmitsLayoutRevision() = runBlocking {
        var revisions = 0
        val job = launch {
            repository.layoutRevision.collect { revisions++ }
        }
        yield()

        assertTrue(repository.addWidget(WidgetKind.WEATHER, WidgetSize.LARGE, page = 0).isSuccess)
        yield()

        val saved = repository.load().getOrThrow()
        assertEquals(1, saved?.pages?.first()?.size)
        val item = saved?.pages?.first()?.first()
        assertEquals(4, item?.spanX)
        assertEquals(4, item?.spanY)
        assertEquals(1, revisions)

        // Regular save() must NOT emit layoutRevision to avoid reload loops.
        assertTrue(repository.save(layout).isSuccess)
        yield()
        assertEquals(1, revisions)
        job.cancel()
    }

    @Test
    fun addWidget_usesAppliedTheme() = runBlocking {
        val theme = WidgetThemeRef("cat", 1, WidgetColors(1, 2, 3, 4, 5))
        themes.setNewWidgetTheme(theme)

        assertTrue(repository.addWidget(WidgetKind.CLOCK, WidgetSize.SMALL, page = 0).isSuccess)

        val key = repository.load().getOrThrow()?.pages?.first()?.first()?.key
        assertEquals(theme, themes.state.value.widgetThemes[key])
    }

    private class FakeDao : HomeItemDao() {
        private var rows = emptyList<HomeItemEntity>()
        override suspend fun getAll(): List<HomeItemEntity> = rows
        override suspend fun clear() {
            rows = emptyList()
        }

        override suspend fun insertAll(items: List<HomeItemEntity>) {
            rows = rows + items
        }
    }

    private class FakeSettings : LauncherSettingsRepository {
        override val settings = MutableStateFlow(LauncherSettings())
        var failOnSave = false

        override suspend fun update(transform: (LauncherSettings) -> LauncherSettings): Result<Unit> {
            if (failOnSave) return Result.failure(IllegalStateException("disk full"))
            settings.update(transform)
            return Result.success(Unit)
        }
    }
}
