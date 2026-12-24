package com.phamthang.launcher.domain.usecase

import com.phamthang.launcher.domain.repository.BadgeNotificationRepository
import com.phamthang.launcher.domain.repository.AppUsageRepository
import com.phamthang.launcher.domain.repository.HiddenAppsRepository
import com.phamthang.launcher.domain.repository.WidgetPrefsRepository
import javax.inject.Inject

/** Các thao tác liên quan tới app từ màn Home (ẩn, ghi nhận mở app, cập nhật trạng thái quyền badge). */
class AppActionsUseCase @Inject constructor(
    private val hiddenAppsRepository: HiddenAppsRepository,
    private val usageRepository: AppUsageRepository,
    private val widgetPrefsRepository: WidgetPrefsRepository,
    private val badgeRepository: BadgeNotificationRepository,
) {
    suspend fun hideApp(key: String): Result<Unit> = hiddenAppsRepository.hide(key)

    suspend fun markAppLaunched(key: String): Result<Unit> = usageRepository.markLaunched(key)

    suspend fun recordAppLaunch(appKey: String) = widgetPrefsRepository.recordAppLaunch(appKey)

    suspend fun refreshBadgeAccessStatus(): Boolean = badgeRepository.refreshAccessStatus()
}
