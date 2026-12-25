package com.phamthang.base.ui.feature.badge_notifications

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.badge.AppBadgeConfig
import com.phamthang.launcher.domain.model.badge.NotificationBucket
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.BadgeNotificationRepository
import com.phamthang.launcher.platform.icon.IconProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppBadgeDetailVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val appRepository: AppRepository = mockk()
    private val badgeRepository: BadgeNotificationRepository = mockk()
    private val iconProvider: IconProvider = mockk()

    private val appsFlow = MutableStateFlow<List<LauncherApp>>(emptyList())
    private val configsFlow = MutableStateFlow<Map<String, AppBadgeConfig>>(emptyMap())

    private fun createViewModel(
        packageName: String?,
        appKey: String = "",
        appLabel: String = "",
    ): AppBadgeDetailVM {
        every { appRepository.observeApps() } returns appsFlow
        every { badgeRepository.appConfigs } returns configsFlow
        every { badgeRepository.configFor(any()) } returns AppBadgeConfig()
        val handle = SavedStateHandle(
            buildMap {
                if (packageName != null) put(AppBadgeDetailActivity.EXTRA_PACKAGE_NAME, packageName)
                put(AppBadgeDetailActivity.EXTRA_APP_KEY, appKey)
                put(AppBadgeDetailActivity.EXTRA_APP_LABEL, appLabel)
            },
        )
        return AppBadgeDetailVM(
            savedStateHandle = handle,
            appRepository = appRepository,
            badgeRepository = badgeRepository,
            iconProvider = iconProvider,
        )
    }

    @Test
    fun blankPackageName_emitsInvalidAndIgnoresToggles() = runTest {
        val vm = createViewModel(packageName = "  ")
        advanceUntilIdle()

        assertEquals(AppBadgeDetailUiState.Invalid, vm.uiState.value)

        vm.toggleMaster()
        vm.toggleBucket(NotificationBucket.CONVERSATIONS)
        advanceUntilIdle()

        coVerify(exactly = 0) { badgeRepository.toggleAppEnabled(any()) }
        coVerify(exactly = 0) { badgeRepository.toggleBucket(any(), any()) }
    }

    @Test
    fun validPackage_matchesAppByKeyOrPackageAndUpdatesConfigReactively() = runTest {
        val pkg = "com.example.chat"
        val appByPkg = LauncherApp("$pkg/Alt", pkg, "Alt", "Alt Chat", category = 4)
        val appByKey = LauncherApp("$pkg/Main", pkg, "Main", "Main Chat", category = 4)
        val updatedConfig = AppBadgeConfig(enabled = false, buckets = setOf(NotificationBucket.SILENT))

        val vm = createViewModel(packageName = pkg, appKey = appByKey.key, appLabel = "Fallback Label")
        val initial = vm.uiState.value as AppBadgeDetailUiState.Ready
        assertEquals("Fallback Label", initial.appLabel)
        assertNull(initial.app)
        assertEquals(AppBadgeConfig(), initial.config)

        appsFlow.value = listOf(appByPkg, appByKey)
        configsFlow.value = mapOf(pkg to updatedConfig)
        advanceUntilIdle()

        val matched = vm.uiState.value as AppBadgeDetailUiState.Ready
        assertEquals(appByKey, matched.app)
        assertEquals("Main Chat", matched.appLabel)
        assertEquals(updatedConfig, matched.config)

        // Falls back to packageName match and fallbackLabel when matched label is blank.
        appsFlow.value = listOf(appByPkg.copy(label = " "))
        advanceUntilIdle()
        val fallback = vm.uiState.value as AppBadgeDetailUiState.Ready
        assertEquals(pkg, fallback.app?.packageName)
        assertEquals("Fallback Label", fallback.appLabel)
    }

    @Test
    fun toggleMasterAndToggleBucket_delegateAndEmitSaveFailedOnError() = runTest {
        val pkg = "com.example.mail"
        coEvery { badgeRepository.toggleAppEnabled(pkg) } returns Result.failure(RuntimeException("prefs"))
        coEvery {
            badgeRepository.toggleBucket(pkg, NotificationBucket.NOTIFICATIONS)
        } returns Result.failure(RuntimeException("prefs"))

        val vm = createViewModel(packageName = pkg, appLabel = "Mail")
        advanceUntilIdle()

        vm.saveFailed.test {
            vm.toggleMaster()
            advanceUntilIdle()
            assertEquals(Unit, awaitItem())

            vm.toggleBucket(NotificationBucket.NOTIFICATIONS)
            advanceUntilIdle()
            assertEquals(Unit, awaitItem())

            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 1) { badgeRepository.toggleAppEnabled(pkg) }
        coVerify(exactly = 1) { badgeRepository.toggleBucket(pkg, NotificationBucket.NOTIFICATIONS) }
    }
}
