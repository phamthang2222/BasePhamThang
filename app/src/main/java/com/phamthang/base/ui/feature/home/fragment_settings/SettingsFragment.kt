package com.phamthang.base.ui.feature.home.fragment_settings

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.phamthang.base.base.BaseFragment
import com.phamthang.base.common.extension.tap
import com.phamthang.base.databinding.FragmentSettingsBinding
import com.phamthang.base.databinding.IncludeSettingRowBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsFragment : BaseFragment<FragmentSettingsBinding>() {
    override fun getViewDataBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentSettingsBinding = FragmentSettingsBinding.inflate(inflater, container, false)

    override fun initView() {
        applyStatusBarInset()
        bindShortcuts()
    }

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
