package com.phamthang.base.ui.default_ui.no_internet

import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.common.Constants
import com.phamthang.base.common.extension.tap
import com.phamthang.base.databinding.ActivityNoInternetBinding
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class NoInternetActivity : BaseActivity<ActivityNoInternetBinding>() {
    override fun getViewBinding(): ActivityNoInternetBinding = ActivityNoInternetBinding.inflate(layoutInflater)

    override fun initView() {
        binding.tvTryAgain.tap {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // For Android 10 and above, prompt the user to enable Wi-Fi
                val panelIntent = Intent(Settings.Panel.ACTION_WIFI)
                startActivity(panelIntent)
            } else {
                AppOpenManager.getInstance().disableAppResumeWithActivity(javaClass)
                // For Android 9 and below, enable Wi-Fi programmatically
                val wifiSettingsIntent = Intent(Settings.ACTION_WIFI_SETTINGS)
                startActivity(wifiSettingsIntent)
            }
        }
    }

    override fun onNetworkChanged(isConnected: Boolean) {
        if (!isConnected) return
        val screen = intent?.extras?.getString(Constants.ScreenKey.SCREEN)
        if (screen == Constants.ScreenKey.SPLASH_ACTIVITY) {
            appRouter.openSplashFresh(this)
        } else {
            finish()
        }
    }

    override fun onBackPressCustom() {
        finishAffinity()
    }
}