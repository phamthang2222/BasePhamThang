package com.phamthang.launcher

import android.content.Context
import com.google.gson.Gson
import com.phamthang.launcher.data.local.prefs.WidgetThemeJson
import com.phamthang.launcher.data.repository.LauncherThemeRepositoryImpl
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.model.theme.WidgetColors
import com.phamthang.launcher.domain.model.theme.WidgetThemeRef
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LauncherThemeRepositoryImplTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var prefs: FakeSharedPreferences
    private lateinit var context: Context
    private val gson = Gson()

    private val colorsA = WidgetColors(1, 2, 3, 4, 5)
    private val colorsB = WidgetColors(10, 20, 30, 40, 50)
    private val themeRefA = WidgetThemeRef("theme_a", 1, colorsA)
    private val themeRefB = WidgetThemeRef("theme_b", 2, colorsB)

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        context = mockk {
            every { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) } returns prefs
        }
    }

    private fun TestScope.newRepo(): Pair<LauncherThemeRepositoryImpl, CoroutineScope> {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val appScope = CoroutineScope(SupervisorJob() + dispatcher)
        return LauncherThemeRepositoryImpl(context, gson, appScope, dispatcher) to appScope
    }

    @Test
    fun applyIconPack_differentPackClearsActiveThemeIdAndIncrementsRevision() = runTest {
        val (repo, appScope) = newRepo()
        try {
            assertTrue(repo.setActiveThemeId("cat_theme").isSuccess)
            val revBefore = repo.state.value.revision

            assertTrue(repo.applyIconPack("dog_pack", version = 3).isSuccess)
            assertNull(repo.state.value.activeThemeId)
            assertEquals("dog_pack", repo.state.value.activeIconPackId)
            assertEquals(3, repo.state.value.activeIconPackVersion)
            assertEquals(revBefore + 1L, repo.state.value.revision)
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun applyIconPack_matchingBundledAndServerThemePreservesActiveThemeId() = runTest {
        val (repo, appScope) = newRepo()
        try {
            repo.setActiveThemeId(BundledTheme.ID)
            repo.applyIconPack(BundledTheme.iconPackIdOf(BundledTheme.ID), version = 1)
            assertEquals(BundledTheme.ID, repo.state.value.activeThemeId)
            assertEquals(BundledTheme.ICON_PACK_ID, repo.state.value.activeIconPackId)

            repo.setActiveThemeId("kitty")
            repo.applyIconPack(BundledTheme.iconPackIdOf("kitty"), version = 2)
            assertEquals("kitty", repo.state.value.activeThemeId)
            assertEquals("kitty", repo.state.value.activeIconPackId)
            assertEquals(2, repo.state.value.activeIconPackVersion)
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun load_migratesLegacyWidgetThemesWhenNewWidgetThemesKeyAbsent() = runTest {
        val legacyMap = mapOf(
            "widget:weather:1" to themeRefA,
            "widget:clock:2" to themeRefB,
        )
        prefs.edit()
            .putString(KEY_WIDGET_THEMES, WidgetThemeJson.encode(legacyMap, gson))
            .commit()

        val (repo, appScope) = newRepo()
        try {
            repo.awaitLoaded()
            advanceUntilIdle()

            assertEquals(
                mapOf(WidgetKind.WEATHER to themeRefA, WidgetKind.CLOCK to themeRefB),
                repo.state.value.newWidgetThemes.byKind,
            )
            assertNull(repo.state.value.newWidgetThemes.fallback)
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun assignThemeToNewWidget_waitsForAwaitLoadedAndAppliesMatchingTheme() = runTest {
        val savedNewThemes = mapOf(
            WidgetKind.WEATHER.id to themeRefA,
            "*" to themeRefB,
        )
        prefs.edit()
            .putString(KEY_NEW_WIDGET_THEMES, WidgetThemeJson.encode(savedNewThemes, gson))
            .putLong(KEY_REVISION, 5L)
            .commit()

        val (repo, appScope) = newRepo()
        try {
            // Init coroutine has not run yet; assignThemeToNewWidget must awaitLoaded() first.
            assertTrue(repo.assignThemeToNewWidget("widget:weather:99").isSuccess)
            assertEquals(themeRefA, repo.state.value.widgetThemes["widget:weather:99"])
            assertEquals(6L, repo.state.value.revision)

            assertTrue(repo.assignThemeToNewWidget("widget:battery:7").isSuccess)
            assertEquals(themeRefB, repo.state.value.widgetThemes["widget:battery:7"])
            assertEquals(7L, repo.state.value.revision)
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun assignThemeToNewWidget_withoutMatchingThemeIsNoOp() = runTest {
        val (repo, appScope) = newRepo()
        try {
            assertTrue(repo.assignThemeToNewWidget("widget:clock:1").isSuccess)
            assertEquals(0L, repo.state.value.revision)
            assertTrue(repo.state.value.widgetThemes.isEmpty())
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun wallpaperResetAndWidgetThemeUpdates_persistAndBumpRevision() = runTest {
        val (repo, appScope) = newRepo()
        try {
            repo.setActiveThemeId("cat")
            repo.setActiveWallpaperId("cat")
            assertEquals("cat", repo.state.value.activeThemeId)

            repo.setActiveWallpaperId("other_wall")
            assertNull(repo.state.value.activeThemeId)
            assertEquals("other_wall", repo.state.value.activeWallpaperId)

            repo.setWidgetTheme(setOf("widget:weather:1"), setOf(WidgetKind.WEATHER), themeRefA)
            assertEquals(themeRefA, repo.state.value.widgetThemes["widget:weather:1"])
            assertEquals(themeRefA, repo.state.value.newWidgetThemes.byKind[WidgetKind.WEATHER])
            assertEquals(themeRefA, repo.state.value.newWidgetThemes.fallback)

            repo.setNewWidgetTheme(themeRefB)
            assertTrue(repo.state.value.newWidgetThemes.byKind.isEmpty())
            assertEquals(themeRefB, repo.state.value.newWidgetThemes.fallback)

            repo.resetIconPack()
            assertNull(repo.state.value.activeIconPackId)
            assertNull(repo.state.value.activeThemeId)
        } finally {
            appScope.cancel()
        }
    }

    private companion object {
        const val PREFS_NAME = "launcher_theme"
        const val KEY_WIDGET_THEMES = "widget_themes"
        const val KEY_NEW_WIDGET_THEMES = "new_widget_themes"
        const val KEY_REVISION = "revision"
    }
}
