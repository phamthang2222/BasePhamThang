package com.phamthang.launcher.domain.usecase

import com.phamthang.launcher.domain.repository.BadgeNotificationRepository
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.repository.AppLibraryRepository
import com.phamthang.launcher.domain.model.app.AppUsage
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.domain.repository.AppUsageRepository
import com.phamthang.launcher.domain.repository.LauncherSettingsRepository
import com.phamthang.launcher.domain.repository.WidgetPrefsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

/** Ảnh chụp bất biến toàn bộ luồng dữ liệu đầu vào của màn Home. */
data class HomeSnapshot(
    val sortedApps: List<LauncherApp>,
    val appsByKey: Map<String, LauncherApp>,
    val settings: LauncherSettings,
    val usage: AppUsage,
    val libraryConfig: AppLibraryConfig,
    val badgeCounts: Map<String, Int>,
    val recentAppKeys: List<String>,
    val photoUris: Map<String, String>,
    val newAppKeys: Set<String>,
    val suggestedApps: List<LauncherApp>,
)

/** Gộp các luồng dữ liệu màn Home thành một [HomeSnapshot] duy nhất để tránh biến mutable rời trong ViewModel. */
class ObserveHomeSnapshotUseCase @Inject constructor(
    private val observeVisibleApps: ObserveVisibleAppsUseCase,
    private val settingsRepository: LauncherSettingsRepository,
    private val usageRepository: AppUsageRepository,
    private val appLibraryRepository: AppLibraryRepository,
    private val badgeRepository: BadgeNotificationRepository,
    private val widgetPrefsRepository: WidgetPrefsRepository,
    private val computeSuggestedApps: ComputeSuggestedAppsUseCase,
) {
    operator fun invoke(): Flow<HomeSnapshot> {
        val coreFlow = combine(
            observeVisibleApps(),
            settingsRepository.settings,
            usageRepository.observeUsage(),
            appLibraryRepository.config,
        ) { apps, settings, usage, libraryConfig ->
            CoreSnapshot(apps, settings, usage, libraryConfig)
        }
        val auxFlow = combine(
            badgeRepository.badgeCounts,
            widgetPrefsRepository.recentAppKeys.onStart { widgetPrefsRepository.awaitLoaded() },
            widgetPrefsRepository.photoUris.onStart { widgetPrefsRepository.awaitLoaded() },
        ) { badgeCounts, recentAppKeys, photoUris ->
            AuxSnapshot(badgeCounts, recentAppKeys, photoUris)
        }
        return combine(coreFlow, auxFlow) { core, aux ->
            HomeSnapshot(
                sortedApps = core.apps,
                appsByKey = core.apps.associateBy { it.key },
                settings = core.settings,
                usage = core.usage,
                libraryConfig = core.libraryConfig,
                badgeCounts = aux.badgeCounts,
                recentAppKeys = aux.recentAppKeys,
                photoUris = aux.photoUris,
                newAppKeys = core.usage.newAppKeys(core.apps),
                suggestedApps = computeSuggestedApps(core.apps, aux.recentAppKeys),
            )
        }
    }

    private data class CoreSnapshot(
        val apps: List<LauncherApp>,
        val settings: LauncherSettings,
        val usage: AppUsage,
        val libraryConfig: AppLibraryConfig,
    )

    private data class AuxSnapshot(
        val badgeCounts: Map<String, Int>,
        val recentAppKeys: List<String>,
        val photoUris: Map<String, String>,
    )
}
