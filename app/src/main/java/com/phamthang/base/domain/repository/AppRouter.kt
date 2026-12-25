package com.phamthang.base.domain.repository

import android.app.Activity

interface AppRouter {
    fun openNoInternet(activity: Activity, fromSplash: Boolean = false)
    fun openSplashFresh(activity: Activity)
    fun resumeLauncherTask(activity: Activity, taskId: Int?)
}
