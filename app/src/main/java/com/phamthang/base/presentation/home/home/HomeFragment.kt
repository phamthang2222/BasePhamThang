package com.phamthang.base.presentation.home.home

import android.view.LayoutInflater
import android.view.ViewGroup
import com.phamthang.base.core.base.BaseBindingFragment
import com.phamthang.base.databinding.FragmentHomeBinding
import com.phamthang.base.core.ui.dialog.DialogReward
import com.phamthang.base.core.extension.logDebug
import com.phamthang.base.core.extension.tap

class HomeFragment : BaseBindingFragment<FragmentHomeBinding>() {

    override fun inflateBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentHomeBinding = FragmentHomeBinding.inflate(inflater, container, false)

    override fun initView() {
        setupRewardDialogListener()
        binding.btnReward.tap {
            DialogReward.newInstance(type = 1).safeShow(childFragmentManager)
        }
    }

    private fun setupRewardDialogListener() {
        childFragmentManager.setFragmentResultListener(DialogReward.REQUEST_KEY, viewLifecycleOwner) { _, bundle ->
            val action = bundle.getString(DialogReward.KEY_ACTION_TYPE)
            when (action) {
                DialogReward.ACTION_WATCH -> {
                    logDebug(message = "ACTION_WATCH")
                }

                DialogReward.ACTION_WATCH_ALL -> {
                    logDebug(message = "ACTION_WATCH_ALL")
                }
            }
        }
    }

}
