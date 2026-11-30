package com.phamthang.base.ui.feature.home.framgent_home

import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import com.phamthang.base.base.BaseFragment
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.FragmentHomeBinding
import com.phamthang.base.dialog.DialogReward
import com.phamthang.base.extention.logDebug
import com.phamthang.base.extention.tap
import com.phamthang.base.ui.feature.game.GameActivity
import com.phamthang.base.ui.feature.game.model.LevelDifficulty

class HomeFragment : BaseFragment<CommonVM, FragmentHomeBinding>() {
    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinging(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentHomeBinding = FragmentHomeBinding.inflate(inflater, container, false)

    override fun initView() {
        setupRewardDialogListener()
        binding.btnReward.tap {
            DialogReward.newInstance(type = 1).safeShow(childFragmentManager)
        }

        binding.btnPlayEasy.tap {
            openGame(7, LevelDifficulty.EASY)
        }

        binding.btnPlayMedium.tap {
            openGame(8, LevelDifficulty.MEDIUM)
        }

        binding.btnPlayHard.tap {
            openGame(1, LevelDifficulty.HARD)
        }
    }

    private fun openGame(levelNumber: Int, difficulty: LevelDifficulty) {
        val intent = Intent(requireContext(), GameActivity::class.java).apply {
            putExtra(GameActivity.KEY_LEVEL_NUMBER, levelNumber)
            putExtra(GameActivity.KEY_DIFFICULTY, difficulty.name)
        }
        startActivity(intent)
    }

    override fun bindViewModel() {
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
