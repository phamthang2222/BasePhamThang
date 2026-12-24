package com.phamthang.launcher

import android.content.Context
import android.content.SharedPreferences
import app.cash.turbine.test
import com.phamthang.launcher.data.repository.AppUsageRepositoryImpl
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AppUsageRepositoryImplTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var prefs: FakeSharedPreferences
    private lateinit var context: Context

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        context = mockk {
            every { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) } returns prefs
        }
    }

    private fun newRepo() = AppUsageRepositoryImpl(context)

    @Test
    fun firstLoad_writesBaselineTime() = runTest {
        val repo = newRepo()
        val usage = repo.observeUsage().first()

        assertTrue(usage.baselineTime > 0L)
        assertEquals(usage.baselineTime, prefs.getLong(KEY_BASELINE, 0L))
        assertTrue(usage.launchCounts.isEmpty())
    }

    @Test
    fun markLaunched_incrementsCountPersistsAndEmitsViaFlow() = runTest {
        val repo = newRepo()
        repo.observeUsage().test {
            val initial = awaitItem()
            assertTrue(initial.launchCounts.isEmpty())

            assertTrue(repo.markLaunched("com.app/Main").isSuccess)
            assertEquals(mapOf("com.app/Main" to 1), awaitItem().launchCounts)
            assertEquals(1, prefs.getInt("count:com.app/Main", 0))

            assertTrue(repo.markLaunched("com.app/Main").isSuccess)
            assertEquals(mapOf("com.app/Main" to 2), awaitItem().launchCounts)
            assertEquals(2, prefs.getInt("count:com.app/Main", 0))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun load_ignoresMalformedKeysAndNonIntValues() = runTest {
        prefs.edit()
            .putLong(KEY_BASELINE, 123_456L)
            .putInt("count:com.valid/Main", 5)
            .putInt("other:com.ignored/Main", 9)
            .putString("count:com.wrongString/Main", "7")
            .putLong("count:com.wrongLong/Main", 3L)
            .putBoolean("count:com.wrongBool/Main", true)
            .commit()

        val usage = newRepo().observeUsage().first()
        assertEquals(123_456L, usage.baselineTime)
        assertEquals(mapOf("com.valid/Main" to 5), usage.launchCounts)
    }

    @Test
    fun markLaunched_rethrowsCancellationException() = runTest {
        val cancellingPrefs = mockk<SharedPreferences>(relaxed = true) {
            every { getLong(KEY_BASELINE, 0L) } returns 1_000L
            every { all } returns mutableMapOf<String, Any?>()
            every { edit() } throws CancellationException("cancelled")
        }
        val cancellingContext = mockk<Context> {
            every { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) } returns cancellingPrefs
        }
        val repo = AppUsageRepositoryImpl(cancellingContext)

        try {
            repo.markLaunched("com.app/Main")
            fail("Expected CancellationException to be rethrown")
        } catch (_: CancellationException) {
            // Expected cancellation propagation.
        }
    }

    private companion object {
        const val PREFS_NAME = "launcher_app_usage"
        const val KEY_BASELINE = "baseline_time"
    }
}
