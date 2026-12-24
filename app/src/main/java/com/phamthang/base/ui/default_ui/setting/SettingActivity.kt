package com.phamthang.base.ui.default_ui.setting

import android.content.Intent
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.vifarmer.ads.lib.Utils.EventTrackingHelper
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import com.google.android.gms.tasks.OnSuccessListener
import com.google.android.gms.tasks.Task
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManager
import com.google.android.play.core.review.ReviewManagerFactory
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.ActivitySettingBinding
import com.phamthang.base.databinding.IncludeSettingRowBinding
import com.phamthang.base.extention.clickWithBounce
import com.phamthang.base.extention.getAppVersionName
import com.phamthang.base.extention.tap
import com.phamthang.base.rate.showRate
import com.phamthang.base.ui.default_ui.language.LanguageSettingActivity
import com.phamthang.base.ui.feature.app_library.AppLibraryActivity
import com.phamthang.base.ui.feature.badge_notifications.BadgeNotificationsActivity
import com.phamthang.base.ui.feature.change_app_icon.ChangeAppIconActivity
import com.phamthang.base.ui.feature.change_app_name.ChangeAppNameActivity
import com.phamthang.base.ui.feature.hidden_apps.HiddenAppsActivity
import com.phamthang.base.ui.feature.home_layout.HomeLayoutActivity
import com.phamthang.base.ui.feature.page_transition.PageTransitionActivity
import com.phamthang.base.ui.feature.theme.ActivityTheme
import com.phamthang.base.ui.feature.weather.WeatherActivity
import com.phamthang.base.utils.Constants
import com.phamthang.base.utils.DataProject
import com.phamthang.base.utils.SystemUtil
import com.phamthang.base.utils.policy
import com.phamthang.base.utils.shareApp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SettingActivity : BaseActivity<CommonVM, ActivitySettingBinding>(){

    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinding(): ActivitySettingBinding = ActivitySettingBinding.inflate(layoutInflater)

    override fun initView() {
       /* EventTrackingHelper.logEvent(this, Constants.TrackingKeys.setting_view)
        if (sharePrefApp.isRated) {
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
                sharePrefApp = sharePrefApp,
                onSuccess = {
                    binding.llRate.visibility = View.GONE
                },
                onDismiss = {

                })
        }

        binding.tvCurrentLanguage.text = getCurrentLanguage()*/


        // app setting

        applyStatusBarInset()
        bindShortcuts()
        bindCustomizeSection()
        bindDisplaySection()
        bindFooter()

    }

    override fun bindViewModel() {

    }

    private fun applyStatusBarInset() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val statusBarTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            view.updatePadding(top = statusBarTop)
            insets
        }
    }

    private fun getCurrentLanguage(): String {
        val currentIsoLang = SystemUtil.getPreLanguage(this)
        val currentLang = DataProject.listLanguage().find {
            it.isoLanguage == currentIsoLang
        }?.languageName

        return currentLang ?: "UnKnown"
    }


    private fun bindShortcuts() {
        binding.cardTheme.clickWithBounce {
            startActivity(Intent(this, ActivityTheme::class.java))
        }
        binding.cardWeather.clickWithBounce {
            startActivity(Intent(this, WeatherActivity::class.java))
        }
    }

    private fun bindCustomizeSection() {
        bindSettingRow(
            binding.rowHomeLayout,
            R.drawable.ic_setting_home_layout,
            R.string.setting_default_other
        ) {
            startActivity(Intent(this, HomeLayoutActivity::class.java))
        }
        bindSettingRow(
            binding.rowAppName,
            R.drawable.ic_setting_app_name,
            R.string.setting_change_app_name
        ) {
            startActivity(Intent(this, ChangeAppNameActivity::class.java))
        }
        bindSettingRow(
            binding.rowAppIcon,
            R.drawable.ic_setting_app_icon,
            R.string.setting_change_app_icon
        ) {
            startActivity(Intent(this, ChangeAppIconActivity::class.java))
        }
    }

    private fun bindDisplaySection() {
        bindSettingRow(
            binding.rowGeneral,
            R.drawable.ic_setting_general,
            R.string.setting_general
        ) {
            // TODO: Navigate to General settings
        }
        bindSettingRow(
            binding.rowPageTransition,
            R.drawable.ic_setting_page_transition,
            R.string.setting_page_transition
        ) {
            startActivity(Intent(this, PageTransitionActivity::class.java))
        }
        bindSettingRow(
            binding.rowAppLibrary,
            R.drawable.ic_setting_app_library,
            R.string.setting_app_library
        ) {
            startActivity(Intent(this, AppLibraryActivity::class.java))
        }
        bindSettingRow(
            binding.rowHiddenApps,
            R.drawable.ic_setting_hidden_apps,
            R.string.setting_hidden_apps
        ) {
            startActivity(Intent(this, HiddenAppsActivity::class.java))
        }
        bindSettingRow(
            binding.rowBadgeNotifications,
            R.drawable.ic_setting_badge_notifications,
            R.string.setting_badge_notifications
        ) {
            startActivity(Intent(this, BadgeNotificationsActivity::class.java))
        }
    }

    private fun bindSettingRow(
        row: IncludeSettingRowBinding,
        @DrawableRes iconRes: Int,
        @StringRes titleRes: Int,
        onClick: () -> Unit
    ) {
        row.ivIcon.setImageResource(iconRes)
        row.tvTitle.setText(titleRes)
        row.root.tap { onClick() }
    }

    private fun bindFooter() {
        binding.tvVersion.text = getString(
            R.string.setting_version,
            this.getAppVersionName()
        )
    }
}