package com.phamthang.base.ui.feature.home.framgent_home

import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.R
import com.phamthang.base.base.BaseFragment
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.FragmentHomeBinding
import com.phamthang.base.dialog.DialogReward
import com.phamthang.base.extention.logDebug
import com.phamthang.base.extention.tap
import com.phamthang.base.ui.feature.game.GameActivity
import com.phamthang.base.ui.feature.game.model.LevelCatalog
import com.phamthang.base.ui.feature.game.model.LevelDifficulty
import com.phamthang.base.ui.feature.home.framgent_home.adapter.SagaMapAdapter
import com.phamthang.base.ui.feature.home.framgent_home.model.SagaMapBuilder

class HomeFragment : BaseFragment<CommonVM, FragmentHomeBinding>() {

    private lateinit var sagaMapAdapter: SagaMapAdapter
    private val allLevels by lazy { LevelCatalog.generate100Levels() }
    private val segments by lazy { SagaMapBuilder.buildSegments(allLevels) }
    private var hasScrolledInitial = false

    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinging(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentHomeBinding = FragmentHomeBinding.inflate(inflater, container, false)

    override fun initView() {
        setupRewardDialogListener()
        setupSagaMap()
        setupControls()
        refreshProgressUi()
    }

    override fun onResume() {
        super.onResume()
        if (::sagaMapAdapter.isInitialized) {
            refreshProgressUi()
        }
    }

    private fun setupSagaMap() {
        val sharePref = baseActivity.sharePrefApp
        val completed = sharePref.getCompletedLevels()
        val currentLevel = sharePref.currentGameLevel.coerceIn(1, LevelCatalog.TOTAL_LEVELS)

        sagaMapAdapter = SagaMapAdapter(
            segments = segments,
            completedLevels = completed,
            currentLevel = currentLevel,
            lockUnplayedLevels = LOCK_UNPLAYED_LEVELS
        ) { item ->
            openGame(
                levelNumber = item.levelNumber,
                difficulty = item.difficulty,
                targetArrows = item.arrowCount
            )
        }

        binding.rvSagaMap.apply {
            layoutManager = LinearLayoutManager(requireContext(), RecyclerView.VERTICAL, true)
            setHasFixedSize(true)
            setItemViewCacheSize(4)
            adapter = sagaMapAdapter
        }

        if (!hasScrolledInitial) {
            binding.rvSagaMap.post {
                if (!hasScrolledInitial && isAdded) {
                    hasScrolledInitial = true
                    scrollToLevelSegment(currentLevel)
                }
            }
        }
    }

    private fun setupControls() {
        binding.btnPlayCurrent.tap {
            val currentLevel = baseActivity.sharePrefApp.currentGameLevel
                .coerceIn(1, LevelCatalog.TOTAL_LEVELS)
            scrollToLevelSegment(currentLevel)
            allLevels.firstOrNull { it.levelNumber == currentLevel }?.let { item ->
                openGame(
                    levelNumber = item.levelNumber,
                    difficulty = item.difficulty,
                    targetArrows = item.arrowCount
                )
            }
        }

        binding.btnReward.tap {
            DialogReward.newInstance(type = 1).safeShow(childFragmentManager)
        }
    }

    private fun scrollToLevelSegment(levelNumber: Int) {
        if (segments.isEmpty()) return
        val segmentIndex = ((levelNumber - 1) / SagaMapBuilder.LEVELS_PER_SEGMENT)
            .coerceIn(0, segments.lastIndex)
        binding.rvSagaMap.scrollToPosition(segmentIndex)
    }

    private fun refreshProgressUi() {
        val sharePref = baseActivity.sharePrefApp
        val completed = sharePref.getCompletedLevels()
        val currentLevel = sharePref.currentGameLevel.coerceIn(1, LevelCatalog.TOTAL_LEVELS)

        binding.tvHomeProgress.text = getString(
            R.string.home_progress_count,
            completed.size,
            LevelCatalog.TOTAL_LEVELS
        )
        binding.btnPlayCurrent.text = getString(R.string.play_current_level, currentLevel)
        sagaMapAdapter.updateProgress(completed, currentLevel)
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

    companion object {
        private const val LOCK_UNPLAYED_LEVELS = false
    }
}
