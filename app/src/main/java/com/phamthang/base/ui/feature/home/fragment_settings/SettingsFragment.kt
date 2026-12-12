package com.phamthang.base.ui.feature.home.fragment_settings

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.GridLayoutManager
import com.phamthang.base.R
import com.phamthang.base.base.BaseFragment
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.FragmentSettingsBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.model.game.ArrowSpeed
import com.phamthang.base.model.game.ArrowStyle
import com.phamthang.base.model.game.ExitEffectTheme
import com.phamthang.base.ui.feature.home.fragment_settings.adapter.ArrowStyleAdapter
import com.phamthang.base.ui.feature.home.fragment_settings.adapter.ExitEffectAdapter

class SettingsFragment : BaseFragment<CommonVM, FragmentSettingsBinding>() {

    private val sharePrefApp get() = baseActivity.sharePrefApp

    private lateinit var arrowStyleAdapter: ArrowStyleAdapter
    private lateinit var exitEffectAdapter: ExitEffectAdapter
    private lateinit var superEffectAdapter: ExitEffectAdapter

    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinging(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentSettingsBinding = FragmentSettingsBinding.inflate(inflater, container, false)

    override fun initView() {
        setupSpeedSelector()
        setupStyleGrid()
        setupExitSparkleSwitch()
        setupExitEffectGrid()
    }

    private fun setupSpeedSelector() {
        renderSpeedState(sharePrefApp.arrowSpeed)

        binding.btnSpeedNormal.tap {
            if (sharePrefApp.arrowSpeed != ArrowSpeed.NORMAL) {
                sharePrefApp.arrowSpeed = ArrowSpeed.NORMAL
                renderSpeedState(ArrowSpeed.NORMAL)
            }
        }

        binding.btnSpeedFast.tap {
            if (sharePrefApp.arrowSpeed != ArrowSpeed.FAST) {
                sharePrefApp.arrowSpeed = ArrowSpeed.FAST
                renderSpeedState(ArrowSpeed.FAST)
            }
        }
    }

    private fun renderSpeedState(selected: ArrowSpeed) {
        val isNormal = selected == ArrowSpeed.NORMAL
        if (isNormal) {
            binding.btnSpeedNormal.setBackgroundResource(R.drawable.bg_segmented_active)
            binding.btnSpeedNormal.setTextColor(Color.WHITE)
            binding.btnSpeedFast.background = null
            binding.btnSpeedFast.setTextColor(Color.parseColor("#B8C3E6"))
        } else {
            binding.btnSpeedFast.setBackgroundResource(R.drawable.bg_segmented_active)
            binding.btnSpeedFast.setTextColor(Color.WHITE)
            binding.btnSpeedNormal.background = null
            binding.btnSpeedNormal.setTextColor(Color.parseColor("#B8C3E6"))
        }
    }

    private fun setupStyleGrid() {
        val savedStyle = sharePrefApp.arrowStyle
        arrowStyleAdapter = ArrowStyleAdapter(initialStyle = savedStyle) { chosenStyle ->
            sharePrefApp.arrowStyle = chosenStyle
        }

        binding.rvArrowStyles.apply {
            layoutManager = GridLayoutManager(requireContext(), 5)
            setHasFixedSize(true)
            itemAnimator = null
            adapter = arrowStyleAdapter
        }

        arrowStyleAdapter.submitList(ArrowStyle.entries)
    }

    private fun setupExitSparkleSwitch() {
        val isEnabled = sharePrefApp.isExitSparkleEnabled
        binding.switchExitSparkle.isChecked = isEnabled
        binding.layoutExitEffectPicker.visibility = if (isEnabled) View.VISIBLE else View.GONE

        binding.switchExitSparkle.setOnCheckedChangeListener { _, isChecked ->
            sharePrefApp.isExitSparkleEnabled = isChecked
            binding.layoutExitEffectPicker.visibility = if (isChecked) View.VISIBLE else View.GONE
        }
    }

    private fun setupExitEffectGrid() {
        val savedTheme = sharePrefApp.exitEffectTheme
        exitEffectAdapter = ExitEffectAdapter(initialTheme = savedTheme) { chosenTheme ->
            sharePrefApp.exitEffectTheme = chosenTheme
            superEffectAdapter.selectTheme(chosenTheme)
        }
        superEffectAdapter = ExitEffectAdapter(initialTheme = savedTheme) { chosenTheme ->
            sharePrefApp.exitEffectTheme = chosenTheme
            exitEffectAdapter.selectTheme(chosenTheme)
        }

        binding.rvExitEffects.apply {
            layoutManager = GridLayoutManager(requireContext(), 4)
            setHasFixedSize(true)
            itemAnimator = null
            adapter = exitEffectAdapter
        }

        binding.rvSuperEffects.apply {
            layoutManager = GridLayoutManager(requireContext(), 4)
            setHasFixedSize(true)
            itemAnimator = null
            adapter = superEffectAdapter
        }

        exitEffectAdapter.submitList(ExitEffectTheme.standardThemes)
        superEffectAdapter.submitList(ExitEffectTheme.superThemes)
    }

    override fun bindViewModel() {
    }
}
