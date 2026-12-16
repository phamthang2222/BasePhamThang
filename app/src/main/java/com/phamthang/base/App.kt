package com.phamthang.base

import com.phamthang.base.ads.AdsHelper
import com.phamthang.base.ui.default_ui.splash.SplashActivity
import com.phamthang.launcher.ui.LauncherActivity
import com.vifarmer.ads.lib.BuildConfig
import com.vifarmer.ads.lib.admob.Admob
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import com.vifarmer.ads.lib.application.AdsApplication
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class App : AdsApplication() {

    override fun onCreate() {
        super.onCreate()
        AppOpenManager.getInstance().disableAppResumeWithActivity(SplashActivity::class.java)
        // Không bao giờ hiện quảng cáo khi người dùng về màn Home (vi phạm chính sách Google Play).
        AppOpenManager.getInstance().disableAppResumeWithActivity(LauncherActivity::class.java)
        Admob.getInstance().tokenEventAdjust = getString(R.string.token_event_adjust)
    }

    override fun getAppTokenAdjust(): String {
        return getString(R.string.adjust_key)
    }

    override fun getFacebookID(): String {
        return getString(R.string.facebook_app_id)
    }

    override fun buildDebug(): Boolean {
        return BuildConfig.DEBUG
    }

    override fun getDebugTech(): Boolean {
        return false //product -> false
    }

    override fun getListTurnOnRemoteKeys(): List<String?> {
        return AdsHelper.listTurnOn
    }
}