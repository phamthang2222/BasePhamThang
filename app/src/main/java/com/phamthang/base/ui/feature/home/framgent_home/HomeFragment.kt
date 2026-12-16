package com.phamthang.base.ui.feature.home.framgent_home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.phamthang.launcher.R as LauncherR
import com.phamthang.base.base.BaseFragment
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.FragmentHomeBinding
import com.phamthang.base.extention.tap
import com.phamthang.launcher.ui.LauncherActivity
import com.phamthang.launcher.utils.DefaultLauncherHelper

/** Màn hướng dẫn: đặt app làm màn hình chính mặc định hoặc mở thử launcher. */
class HomeFragment : BaseFragment<CommonVM, FragmentHomeBinding>() {

    private val roleRequestLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { renderDefaultStatus() }

    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinging(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentHomeBinding = FragmentHomeBinding.inflate(inflater, container, false)

    override fun initView() {
        binding.btnSetDefault.tap { requestDefaultLauncher() }
        binding.btnOpenLauncher.tap {
            startActivity(Intent(requireContext(), LauncherActivity::class.java))
        }
    }

    override fun bindViewModel() = Unit

    override fun onResume() {
        super.onResume()
        renderDefaultStatus()
    }

    private fun renderDefaultStatus() {
        if (!isBindingInitializer) return
        val isDefault = DefaultLauncherHelper.isDefaultLauncher(requireContext())
        binding.tvDefaultStatus.setText(
            if (isDefault) LauncherR.string.launcher_is_default else LauncherR.string.launcher_is_not_default
        )
        binding.btnSetDefault.alpha = if (isDefault) DISABLED_ALPHA else 1f
    }

    private fun requestDefaultLauncher() {
        val context = requireContext()
        try {
            roleRequestLauncher.launch(DefaultLauncherHelper.createRequestIntent(context))
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(DefaultLauncherHelper.fallbackIntent())
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(context, LauncherR.string.launcher_settings_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private companion object {
        const val DISABLED_ALPHA = 0.5f
    }
}
