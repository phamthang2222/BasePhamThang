package com.phamthang.base.presentation.default_ui.setting

import android.view.View
import androidx.lifecycle.lifecycleScope
import com.vifarmer.ads.lib.Utils.EventTrackingHelper
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import com.google.android.gms.tasks.OnSuccessListener
import com.google.android.gms.tasks.Task
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManager
import com.google.android.play.core.review.ReviewManagerFactory
import com.phamthang.base.R
import com.phamthang.base.core.base.BaseBindingActivity
import com.phamthang.base.databinding.ActivitySettingBinding
import com.phamthang.base.core.extension.clickWithBounce
import com.phamthang.base.core.extension.getAppVersionName
import com.phamthang.base.core.ui.rate.showRate
import com.phamthang.base.presentation.default_ui.language.LanguageSettingActivity
import com.phamthang.base.core.util.Constants
import com.phamthang.base.presentation.default_ui.language.LanguageCatalog
import com.phamthang.base.core.util.SystemUtil
import com.phamthang.base.core.util.policy
import com.phamthang.base.core.util.shareApp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SettingActivity : BaseBindingActivity<ActivitySettingBinding>(){

    override fun inflateBinding(): ActivitySettingBinding = ActivitySettingBinding.inflate(layoutInflater)

    override fun initView() {
        EventTrackingHelper.logEvent(this, Constants.TrackingKeys.setting_view)
        if (appPreferences.isRated) {
            binding.llRate.visibility = View.GONE
        } else {
            binding.llRate.visibility = View.VISIBLE
        }
        val ver = getAppVersionName()
        binding.tvAppVersion.text = getString(R.string.version, ver)

        binding.llLanguage.clickWithBounce {
            EventTrackingHelper.logEvent(this, Constants.TrackingKeys.setting_language_click)
            showActivity(LanguageSettingActivity::class.java, null)
        }
        binding.llShare.clickWithBounce {
            EventTrackingHelper.logEvent(this, Constants.TrackingKeys.setting_share_click)
            shareApp()
        }

        binding.llPolicy.clickWithBounce {
            EventTrackingHelper.logEvent(this, Constants.TrackingKeys.setting_policy_click)
            policy()
        }
        binding.llRate.clickWithBounce {
            showRate(
                appPreferences = appPreferences,
                onSuccess = {
                    binding.llRate.visibility = View.GONE
                },
                onDismiss = {

                })
        }

        binding.tvCurrentLanguage.text = getCurrentLanguage()

    }

    override fun onResume() {
        super.onResume()

        lifecycleScope.launch {
            delay(500L)
            AppOpenManager.getInstance().enableAppResumeWithActivity(SettingActivity::class.java)
        }
    }

    private fun getCurrentLanguage(): String {
        val currentIsoLang = SystemUtil.getPreLanguage(this)
        val currentLang = LanguageCatalog.listLanguage().find {
            it.isoLanguage == currentIsoLang
        }?.languageName

        return currentLang ?: "UnKnown"
    }

}
