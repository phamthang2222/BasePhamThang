package com.phamthang.base.ui.default_ui.setting

import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.ActivitySettingBinding
import com.phamthang.base.databinding.IncludeSettingRowBinding
import com.phamthang.base.extention.clickWithBounce
import com.phamthang.base.extention.getAppVersionName
import com.phamthang.base.extention.tap
import com.phamthang.base.ui.feature.app_library.AppLibraryActivity
import com.phamthang.base.ui.feature.badge_notifications.BadgeNotificationsActivity
import com.phamthang.base.ui.feature.change_app_icon.ChangeAppIconActivity
import com.phamthang.base.ui.feature.change_app_name.ChangeAppNameActivity
import com.phamthang.base.ui.feature.general.GeneralActivity
import com.phamthang.base.ui.feature.hidden_apps.HiddenAppsActivity
import com.phamthang.base.ui.feature.home_layout.HomeLayoutActivity
import com.phamthang.base.ui.feature.page_transition.PageTransitionActivity
import com.phamthang.base.ui.feature.theme.ActivityTheme
import com.phamthang.base.ui.feature.weather.WeatherActivity
import com.phamthang.base.utils.DefaultLauncherRequester
import com.phamthang.launcher.platform.system.DefaultLauncherHelper
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingActivity : BaseActivity<CommonVM, ActivitySettingBinding>(){

    private val defaultLauncherRequester = DefaultLauncherRequester(this)

    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinding(): ActivitySettingBinding = ActivitySettingBinding.inflate(layoutInflater)

    override fun initView() {
        applyStatusBarInset()
        bindShortcuts()
        bindCustomizeSection()
        bindDisplaySection()
        bindFooter()
        binding.bannerDefaultLauncher.btnExplore.tap { defaultLauncherRequester.request() }
    }

    override fun bindViewModel() {

    }

    /** Vừa đặt mặc định xong rồi quay lại thì banner tự ẩn. */
    override fun onResume() {
        super.onResume()
        binding.bannerDefaultLauncher.root.isVisible = !DefaultLauncherHelper.isDefaultLauncher(this)
    }

    private fun applyStatusBarInset() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val statusBarTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            view.updatePadding(top = statusBarTop)
            insets
        }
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
            startActivity(Intent(this, GeneralActivity::class.java))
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