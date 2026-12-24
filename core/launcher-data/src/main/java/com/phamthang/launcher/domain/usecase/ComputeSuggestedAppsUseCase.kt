package com.phamthang.launcher.domain.usecase

import com.phamthang.launcher.domain.model.app.LauncherApp
import javax.inject.Inject

/**
 * Tính danh sách app gợi ý: ưu tiên app mở gần đây trong [recentKeys], sau đó bổ sung từ [sortedApps].
 * Đặt [excludeSettings] = true trên Home để mục Setting không tự chiếm chỗ đầu; false khi xem trước widget.
 */
class ComputeSuggestedAppsUseCase @Inject constructor() {
    operator fun invoke(
        sortedApps: List<LauncherApp>,
        recentKeys: List<String>,
        limit: Int = DEFAULT_LIMIT,
        excludeSettings: Boolean = true,
    ): List<LauncherApp> {
        if (sortedApps.isEmpty() || limit <= 0) return emptyList()
        val appsByKey = sortedApps.associateBy { it.key }
        val result = ArrayList<LauncherApp>(limit)
        val seen = HashSet<String>(limit)
        for (key in recentKeys) {
            val app = appsByKey[key] ?: continue
            if (seen.add(key)) {
                result.add(app)
                if (result.size >= limit) return result
            }
        }
        for (app in sortedApps) {
            if ((!excludeSettings || !app.isLauncherSettings) && seen.add(app.key)) {
                result.add(app)
                if (result.size >= limit) return result
            }
        }
        return result
    }

    companion object {
        const val DEFAULT_LIMIT = 4
    }
}
