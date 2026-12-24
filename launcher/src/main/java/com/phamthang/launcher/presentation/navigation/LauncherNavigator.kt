package com.phamthang.launcher.presentation.navigation

import android.content.Context

/** Điều hướng từ module :launcher sang các màn hình thuộc module :app. */
interface LauncherNavigator {
    fun openSettings(context: Context)
    fun openAddWidget(context: Context, page: Int = 0)

    /** Màn thời tiết chi tiết. */
    fun openWeather(context: Context)
}
