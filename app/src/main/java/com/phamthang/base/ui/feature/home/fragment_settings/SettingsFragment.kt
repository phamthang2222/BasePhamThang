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

}
