package com.phamthang.base.presentation.default_ui.no_internet

import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.phamthang.base.core.base.BaseBindingActivity
import com.phamthang.base.core.extension.tap
import com.phamthang.base.core.util.Constants
import com.phamthang.base.databinding.ActivityNoInternetBinding
import com.phamthang.base.presentation.default_ui.splash.SplashActivity
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class NoInternetActivity : BaseBindingActivity<ActivityNoInternetBinding>() {
    override fun inflateBinding(): ActivityNoInternetBinding = ActivityNoInternetBinding.inflate(layoutInflater)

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
        if (isConnected) {
            val screen = intent?.extras?.getString(Constants.ScreenKey.SCREEN)
            if (screen == Constants.ScreenKey.SPLASH_ACTIVITY) {
                val myIntent = Intent(this, SplashActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(myIntent)
            } else {
                finish()
            }
        }
    }

    override fun onBackPressCustom() {
        finishAffinity()
    }
}
