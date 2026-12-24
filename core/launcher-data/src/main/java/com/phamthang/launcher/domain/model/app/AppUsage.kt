package com.phamthang.launcher.domain.model.app

/**
 * Thống kê mở app do launcher tự đếm (không cần quyền đặc biệt).
 *
 * @property baselineTime lúc launcher chạy lần đầu: app cài trước thời điểm này không bị coi là "mới".
 * @property launchCounts số lần mở theo key của app (dùng cho chấm "mới" và nhóm Gợi ý trong Thư viện).
 */
data class AppUsage(
    val baselineTime: Long = Long.MAX_VALUE,
    val launchCounts: Map<String, Int> = emptyMap(),
) {
    /** App mới cài sau khi dùng launcher và chưa mở lần nào thì hiện chấm xanh trước tên, giống iOS. */
    fun isNew(key: String, firstInstallTime: Long): Boolean =
        firstInstallTime > baselineTime && launchCounts[key] == null

    /** Key của mọi app "mới" trong [apps], xem [isNew]. */
    fun newAppKeys(apps: List<LauncherApp>): Set<String> =
        apps.filter { isNew(it.key, it.firstInstallTime) }.mapTo(mutableSetOf()) { it.key }
}
