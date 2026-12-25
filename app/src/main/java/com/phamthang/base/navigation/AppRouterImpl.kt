package com.phamthang.base.navigation

import android.app.Activity
import android.content.Intent
import com.phamthang.base.common.Constants
import com.phamthang.base.domain.repository.AppRouter
import com.phamthang.base.ui.default_ui.no_internet.NoInternetActivity
import com.phamthang.base.ui.default_ui.splash.SplashActivity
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
}
