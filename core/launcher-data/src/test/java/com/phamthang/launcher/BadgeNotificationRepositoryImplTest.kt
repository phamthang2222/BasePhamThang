package com.phamthang.launcher

import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.provider.Settings
import com.google.gson.Gson
import com.phamthang.launcher.data.repository.BadgeNotificationRepositoryImpl
import com.phamthang.launcher.domain.model.badge.ActiveNotificationInfo
import com.phamthang.launcher.domain.model.badge.AppBadgeConfig
import com.phamthang.launcher.domain.model.badge.NotificationBucket
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.unmockkConstructor
import io.mockk.unmockkStatic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BadgeNotificationRepositoryImplTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var prefs: FakeSharedPreferences
    private lateinit var context: Context
    private lateinit var resolver: ContentResolver
    private val gson = Gson()

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        resolver = mockk(relaxed = true)
        context = mockk {
            every { getSharedPreferences(BadgeNotificationRepositoryImpl.PREFS_NAME, Context.MODE_PRIVATE) } returns prefs
            every { contentResolver } returns resolver
            every { packageName } returns TEST_PACKAGE
        }
        mockkStatic(Settings.Secure::class)
        mockkStatic(ComponentName::class)
        mockkConstructor(ComponentName::class)
        every { Settings.Secure.getString(resolver, ENABLED_NOTIFICATION_LISTENERS) } returns null
        every { anyConstructed<ComponentName>().flattenToString() } returns "$TEST_PACKAGE/$LISTENER_CLASS"
        every { anyConstructed<ComponentName>().flattenToShortString() } returns "$TEST_PACKAGE/$LISTENER_CLASS"
        every { anyConstructed<ComponentName>().packageName } returns TEST_PACKAGE
        every { anyConstructed<ComponentName>().className } returns LISTENER_CLASS
        every { ComponentName.unflattenFromString(any()) } returns null
    }

    @After
    fun tearDown() {
        unmockkConstructor(ComponentName::class)
        unmockkStatic(ComponentName::class)
        unmockkStatic(Settings.Secure::class)
    }

    private fun TestScope.newRepo(): Pair<BadgeNotificationRepositoryImpl, CoroutineScope> {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val appScope = CoroutineScope(SupervisorJob() + dispatcher)
        return BadgeNotificationRepositoryImpl(context, gson, appScope, dispatcher) to appScope
    }

    @Test
    fun refreshAccessStatus_checksSettingsSecureAndComponentName() = runTest {
        val (repo, appScope) = newRepo()
        try {
            advanceUntilIdle()
            assertFalse(repo.isAccessGranted.value)

            every { Settings.Secure.getString(resolver, ENABLED_NOTIFICATION_LISTENERS) } returns
                "com.other/Service"
            assertFalse(repo.refreshAccessStatus())
            assertFalse(repo.isAccessGranted.value)

            every { Settings.Secure.getString(resolver, ENABLED_NOTIFICATION_LISTENERS) } returns
                "com.other/Service:$TEST_PACKAGE/$LISTENER_CLASS"
            assertTrue(repo.refreshAccessStatus())
            assertTrue(repo.isAccessGranted.value)

            val parsed = mockk<ComponentName> {
                every { packageName } returns TEST_PACKAGE
                every { className } returns LISTENER_CLASS
            }
            every { Settings.Secure.getString(resolver, ENABLED_NOTIFICATION_LISTENERS) } returns
                "alias/entry"
            every { ComponentName.unflattenFromString("alias/entry") } returns parsed
            assertTrue(repo.refreshAccessStatus())
            assertTrue(repo.isAccessGranted.value)
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun toggleAppEnabledAndToggleBucket_areAtomicAndSkipBucketWhenDisabled() = runTest {
        val (repo, appScope) = newRepo()
        try {
            advanceUntilIdle()
            assertTrue(repo.toggleAppEnabled("com.chat").isSuccess)
            assertFalse(repo.configFor("com.chat").enabled)

            val commitsAfterDisable = prefs.commitCount
            assertTrue(repo.toggleBucket("com.chat", NotificationBucket.SILENT).isSuccess)
            assertEquals(commitsAfterDisable, prefs.commitCount)
            assertFalse(repo.configFor("com.chat").enabled)
            assertTrue(NotificationBucket.SILENT in repo.configFor("com.chat").buckets)

            assertTrue(repo.toggleAppEnabled("com.chat").isSuccess)
            assertTrue(repo.configFor("com.chat").enabled)
            assertTrue(repo.toggleBucket("com.chat", NotificationBucket.SILENT).isSuccess)
            assertFalse(NotificationBucket.SILENT in repo.configFor("com.chat").buckets)
            assertTrue(repo.toggleBucket("com.chat", NotificationBucket.SILENT).isSuccess)
            assertTrue(NotificationBucket.SILENT in repo.configFor("com.chat").buckets)
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun updateActiveNotificationsBeforeInitialLoad_recomputesAfterEnsureLoadedLocked() = runTest {
        prefs.edit().putString(
            KEY_APP_CONFIGS,
            """{"com.chat":{"enabled":false,"buckets":["REAL_TIME","CONVERSATIONS","NOTIFICATIONS","SILENT"]}}""",
        ).commit()
        prefs.resetCounters()

        val (repo, appScope) = newRepo()
        try {
            repo.updateActiveNotifications(
                listOf(
                    ActiveNotificationInfo("1", "com.chat", NotificationBucket.CONVERSATIONS),
                    ActiveNotificationInfo("2", "com.mail", NotificationBucket.NOTIFICATIONS),
                ),
            )
            // Before initial load completes, config is empty so com.chat is counted.
            assertEquals(mapOf("com.chat" to 1, "com.mail" to 1), repo.badgeCounts.value)

            // Once ensureLoadedLocked() runs, _badgeCounts must recompute using persisted config.
            advanceUntilIdle()
            assertEquals(mapOf("com.mail" to 1), repo.badgeCounts.value)
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun returningToDefaultConfig_removesKeyFromPrefs() = runTest {
        val (repo, appScope) = newRepo()
        try {
            advanceUntilIdle()
            assertTrue(repo.setBucketEnabled("com.mail", NotificationBucket.SILENT, false).isSuccess)
            assertTrue(prefs.contains(KEY_APP_CONFIGS))

            assertTrue(repo.setBucketEnabled("com.mail", NotificationBucket.SILENT, true).isSuccess)
            assertFalse(prefs.contains(KEY_APP_CONFIGS))
            assertTrue(repo.appConfigs.value.isEmpty())
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun unknownEnumBucketAndInvalidEntries_areFilteredOnLoad() = runTest {
        prefs.edit().putString(
            KEY_APP_CONFIGS,
            """
            {
              "com.chat": {"enabled": true, "buckets": ["REAL_TIME", "UNKNOWN_BUCKET", null]},
              "  ": {"enabled": false, "buckets": ["REAL_TIME"]},
              "com.null": null,
              "com.default": {"enabled": true, "buckets": ["REAL_TIME", "CONVERSATIONS", "NOTIFICATIONS", "SILENT"]}
            }
            """.trimIndent(),
        ).commit()

        val (repo, appScope) = newRepo()
        try {
            advanceUntilIdle()
            assertEquals(
                mapOf("com.chat" to AppBadgeConfig(enabled = true, buckets = setOf(NotificationBucket.REAL_TIME))),
                repo.appConfigs.value,
            )
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun commitFalse_returnsFailureAndDoesNotMutateState() = runTest {
        val (repo, appScope) = newRepo()
        try {
            advanceUntilIdle()
            repo.updateActiveNotifications(
                listOf(ActiveNotificationInfo("1", "com.chat", NotificationBucket.REAL_TIME)),
            )
            prefs.commitResult = false

            assertTrue(repo.toggleAppEnabled("com.chat").isFailure)
            assertTrue(repo.setBucketEnabled("com.chat", NotificationBucket.REAL_TIME, false).isFailure)
            assertTrue(repo.appConfigs.value.isEmpty())
            assertEquals(mapOf("com.chat" to 1), repo.badgeCounts.value)
        } finally {
            appScope.cancel()
        }
    }

    private companion object {
        const val TEST_PACKAGE = "com.phamthang.test"
        const val LISTENER_CLASS = "com.phamthang.launcher.badge.LauncherNotificationListenerService"
        const val ENABLED_NOTIFICATION_LISTENERS = "enabled_notification_listeners"
        const val KEY_APP_CONFIGS = "app_configs_json"
    }
}
