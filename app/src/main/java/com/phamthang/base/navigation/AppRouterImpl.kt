package com.phamthang.base.navigation

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Build
import com.phamthang.base.common.Constants
import com.phamthang.base.domain.repository.AppRouter
import com.phamthang.base.ui.default_ui.no_internet.NoInternetActivity
import com.phamthang.base.ui.default_ui.splash.SplashActivity
import com.phamthang.launcher.ui.LauncherActivity
import javax.inject.Inject

class AppRouterImpl @Inject constructor() : AppRouter {

    override fun openNoInternet(activity: Activity, fromSplash: Boolean) {
        val intent = Intent(activity, NoInternetActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (fromSplash) {
                putExtra(Constants.ScreenKey.SCREEN, Constants.ScreenKey.SPLASH_ACTIVITY)
            }
        }
        activity.startActivity(intent)
    }

    override fun openSplashFresh(activity: Activity) {
        val intent = Intent(activity, SplashActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            )
        }
        activity.startActivity(intent)
    }

    override fun resumeLauncherTask(activity: Activity, taskId: Int?) {
        val moved = taskId?.let { targetTaskId ->
            runCatching {
                val manager = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val matchingTask = manager?.appTasks?.firstOrNull { appTask ->
                    val info = appTask.taskInfo ?: return@firstOrNull false
                    val matchesId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        info.taskId == targetTaskId
                    } else {
                        @Suppress("DEPRECATION")
                        info.id == targetTaskId
                    }
                    matchesId && info.topActivity != null
                }
                if (matchingTask != null) {
                    matchingTask.moveToFront()
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
        } ?: false
        if (!moved) {
            val intent = Intent(activity, LauncherActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(intent)
        }
    }
}
