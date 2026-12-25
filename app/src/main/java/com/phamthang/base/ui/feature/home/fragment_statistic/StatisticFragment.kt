package com.phamthang.base.ui.feature.home.fragment_statistic

import android.view.LayoutInflater
import android.view.ViewGroup
import com.phamthang.base.base.BaseFragment
import com.phamthang.base.databinding.FragmentSettingsBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class StatisticFragment : BaseFragment<FragmentSettingsBinding>() {
    override fun getViewDataBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentSettingsBinding = FragmentSettingsBinding.inflate(inflater, container, false)

    override fun initView() {

    }

}