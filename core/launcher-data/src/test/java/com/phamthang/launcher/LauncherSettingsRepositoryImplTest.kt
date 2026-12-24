package com.phamthang.launcher

import android.content.Context
import android.content.SharedPreferences
import app.cash.turbine.test
import com.phamthang.launcher.data.repository.LauncherSettingsRepositoryImpl
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.domain.model.home.PageTransition
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class LauncherSettingsRepositoryImplTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var backingPrefs: FakeSharedPreferences
    private lateinit var prefs: CountingSharedPreferences
    private lateinit var context: Context

    @Before
    fun setUp() {
        backingPrefs = FakeSharedPreferences()
        prefs = CountingSharedPreferences(backingPrefs)
        context = mockk {
            every { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) } returns prefs
        }
    }

    private fun newRepo() = LauncherSettingsRepositoryImpl(context)

    @Test
    fun lazyLoad_doesNotTouchPrefsUntilCollected_andReadsOnlyOnce() = runTest {
        backingPrefs.edit()
            .putString(KEY_GRID, "5x6")
            .putString(KEY_TRANSITION, "FLIP")
            .putInt(KEY_TEXT_SIZE_PERCENT, 110)
            .commit()
        backingPrefs.resetCounters()

        val repo = newRepo()
        verify(exactly = 0) { context.getSharedPreferences(any(), any()) }

        repo.settings.test {
            val loaded = awaitItem()
            assertEquals(GridSize(5, 6), loaded.grid)
            assertEquals(PageTransition.FLIP, loaded.transition)
            assertEquals(110, loaded.textSizePercent)
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(1, prefs.gridReads.get())

        assertTrue(repo.update { it.copy(hideAppName = true) }.isSuccess)
        assertEquals(1, prefs.gridReads.get())
    }

    @Test
    fun textSizePercent_isClampedToMinAndMaxOnLoad() = runTest {
        backingPrefs.edit().putInt(KEY_TEXT_SIZE_PERCENT, 10).commit()
        assertEquals(
            LauncherSettings.MIN_TEXT_SIZE_PERCENT,
            newRepo().settings.first().textSizePercent,
        )

        backingPrefs.edit().putInt(KEY_TEXT_SIZE_PERCENT, 250).commit()
        assertEquals(
            LauncherSettings.MAX_TEXT_SIZE_PERCENT,
            newRepo().settings.first().textSizePercent,
        )
    }

    @Test
    fun duplicateUpdate_skipsDiskWrite() = runTest {
        val repo = newRepo()
        assertTrue(repo.update { it.copy(hideAppName = true) }.isSuccess)
        assertEquals(1, backingPrefs.commitCount)

        assertTrue(repo.update { it.copy(hideAppName = true) }.isSuccess)
        assertEquals(1, backingPrefs.commitCount)

        assertTrue(repo.update { it.copy(autoArrange = true) }.isSuccess)
        assertEquals(2, backingPrefs.commitCount)
    }

    @Test
    fun corruptedPrefs_fallBackToDefaultSettings() = runTest {
        backingPrefs.throwOnRead = IllegalStateException("corrupt")
        assertEquals(LauncherSettings(), newRepo().settings.first())

        backingPrefs.throwOnRead = null
        backingPrefs.edit().putString(KEY_TEXT_SIZE_PERCENT, "not_an_int").commit()
        assertEquals(LauncherSettings(), newRepo().settings.first())
    }

    private class CountingSharedPreferences(
        private val delegate: FakeSharedPreferences,
    ) : SharedPreferences by delegate {
        val gridReads = AtomicInteger(0)

        override fun getString(key: String?, defValue: String?): String? {
            if (key == KEY_GRID) gridReads.incrementAndGet()
            return delegate.getString(key, defValue)
        }
    }

    private companion object {
        const val PREFS_NAME = "launcher_settings"
        const val KEY_GRID = "home_grid"
        const val KEY_TRANSITION = "page_transition"
        const val KEY_TEXT_SIZE_PERCENT = "text_size_percent"
    }
}
