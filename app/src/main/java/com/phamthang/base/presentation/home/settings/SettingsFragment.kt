package com.phamthang.base.presentation.home.settings

import android.view.LayoutInflater
import android.view.ViewGroup
import com.phamthang.base.core.base.BaseBindingFragment
import com.phamthang.base.databinding.FragmentSettingsBinding

class SettingsFragment : BaseBindingFragment<FragmentSettingsBinding>() {

    override fun inflateBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentSettingsBinding = FragmentSettingsBinding.inflate(inflater, container, false)

    override fun initView() {

    }

}
