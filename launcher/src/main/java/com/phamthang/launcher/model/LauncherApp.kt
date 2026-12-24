package com.phamthang.launcher.model

import android.os.UserHandle

/**
 * Một app có thể mở được từ launcher (một activity MAIN/LAUNCHER).
 * [key] = "package/activity" và là khóa duy nhất để lưu bố cục.
 */
data class LauncherApp(
    val key: String,
    val packageName: String,
    val activityName: String,
    val label: String,
    val category: Int,
    val user: UserHandle,
    /** Thời điểm cài app lần đầu (ms), dùng để hiện chấm xanh "app mới". */
    val firstInstallTime: Long = 0L,
    /** Tên gốc của app do hệ thống cung cấp, dùng để so sánh và đặt lại tên tuỳ chỉnh. */
    val originalLabel: String = label,
) {
    /** True nếu đây là icon mở màn Setting của chính launcher, không phải một app cài trên máy. */
    val isLauncherSettings: Boolean get() = activityName == SETTINGS_ACTIVITY_NAME

    companion object {
        /** Tên quy ước của mục Setting. Không phải activity thật, để đổi tên màn Setting thì bố cục đã lưu vẫn đúng. */
        const val SETTINGS_ACTIVITY_NAME = "launcher.settings"

        /** Key của mục Setting trong bố cục. */
        fun settingsKey(packageName: String): String = "$packageName/$SETTINGS_ACTIVITY_NAME"
    }
}
