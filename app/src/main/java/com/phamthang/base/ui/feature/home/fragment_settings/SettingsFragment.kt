package com.phamthang.base.ui.feature.home.fragment_settings

import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.phamthang.base.R
import com.phamthang.base.base.BaseFragment
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.FragmentSettingsBinding
import com.phamthang.base.databinding.IncludeSettingRowBinding
import com.phamthang.base.extention.clickWithBounce
import com.phamthang.base.extention.getAppVersionName
import com.phamthang.base.extention.tap
import com.phamthang.base.ui.feature.hidden_apps.HiddenAppsActivity
import com.phamthang.base.ui.feature.home_layout.HomeLayoutActivity
import com.phamthang.base.ui.feature.weather.WeatherActivity

class SettingsFragment : BaseFragment<CommonVM, FragmentSettingsBinding>() {
    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinging(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentSettingsBinding = FragmentSettingsBinding.inflate(inflater, container, false)

    override fun initView() {
        applyStatusBarInset()
        bindShortcuts()
        bindCustomizeSection()
        bindDisplaySection()
        bindFooter()
    }

    override fun bindViewModel() = Unit

    private fun applyStatusBarInset() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val statusBarTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            view.updatePadding(top = statusBarTop)
            insets
        }
    }

    private fun bindShortcuts() {
        binding.cardTheme.clickWithBounce {
            // TODO: Navigate to Theme screen
        }
        binding.cardWeather.clickWithBounce {
            startActivity(Intent(requireContext(), WeatherActivity::class.java))
        }
    }

    private fun bindCustomizeSection() {
        bindSettingRow(
            binding.rowHomeLayout,
            R.drawable.ic_setting_home_layout,
            R.string.setting_default_other
        ) {
            startActivity(Intent(requireContext(), HomeLayoutActivity::class.java))
        }
        bindSettingRow(
            binding.rowAppName,
            R.drawable.ic_setting_app_name,
            R.string.setting_change_app_name
        ) {
            // TODO: Navigate to Change app name
        }
        bindSettingRow(
            binding.rowAppIcon,
            R.drawable.ic_setting_app_icon,
            R.string.setting_change_app_icon
        ) {
            // TODO: Navigate to Change app icon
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
            // TODO: Navigate to Page transition
        }
        bindSettingRow(
            binding.rowAppLibrary,
            R.drawable.ic_setting_app_library,
            R.string.setting_app_library
        ) {
            // TODO: Navigate to App library
        }
        bindSettingRow(
            binding.rowHiddenApps,
            R.drawable.ic_setting_hidden_apps,
            R.string.setting_hidden_apps
        ) {
            startActivity(Intent(requireContext(), HiddenAppsActivity::class.java))
        }
        bindSettingRow(
            binding.rowBadgeNotifications,
            R.drawable.ic_setting_badge_notifications,
            R.string.setting_badge_notifications
        ) {
            // TODO: Navigate to Badge notifications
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
            requireContext().getAppVersionName()
        )
    }
}
