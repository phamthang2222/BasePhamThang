package com.phamthang.base.ui.feature.home.framgent_home

import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.GridLayoutManager
import com.phamthang.base.base.BaseFragment
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.FragmentHomeBinding
import com.phamthang.base.dialog.DialogReward
import com.phamthang.base.extention.logDebug
import com.phamthang.base.extention.tap
import com.phamthang.base.ui.feature.game.GameActivity
import com.phamthang.base.ui.feature.game.model.LevelCatalog
import com.phamthang.base.ui.feature.game.model.LevelDifficulty
import com.phamthang.base.ui.feature.home.framgent_home.adapter.LevelAdapter

class HomeFragment : BaseFragment<CommonVM, FragmentHomeBinding>() {

    private lateinit var levelAdapter: LevelAdapter

    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinging(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentHomeBinding = FragmentHomeBinding.inflate(inflater, container, false)

    override fun initView() {
        setupRewardDialogListener()
        setupLevelList()

        binding.btnReward.tap {
            DialogReward.newInstance(type = 1).safeShow(childFragmentManager)
        }
    }

    private fun setupLevelList() {
        levelAdapter = LevelAdapter { item ->
            openGame(
                levelNumber = item.levelNumber,
                difficulty = item.difficulty,
                targetArrows = item.arrowCount
            )
        }

        binding.rvLevels.apply {
            layoutManager = GridLayoutManager(requireContext(), 3)
            setHasFixedSize(true)
            adapter = levelAdapter
        }

        levelAdapter.submitList(LevelCatalog.generate100Levels())
    }

    private fun openGame(
        levelNumber: Int,
        difficulty: LevelDifficulty,
        targetArrows: Int
    ) {
        val intent = Intent(requireContext(), GameActivity::class.java).apply {
            putExtra(GameActivity.KEY_LEVEL_NUMBER, levelNumber)
            putExtra(GameActivity.KEY_DIFFICULTY, difficulty.name)
            putExtra(GameActivity.KEY_TARGET_ARROWS, targetArrows)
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
