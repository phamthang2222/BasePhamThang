package com.phamthang.base.ui.feature.home.framgent_home

import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.R
import com.phamthang.base.base.BaseFragment
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.FragmentHomeBinding
import com.phamthang.base.dialog.DialogReward
import com.phamthang.base.extention.logDebug
import com.phamthang.base.extention.tap
import com.phamthang.base.model.game.LevelCatalog
import com.phamthang.base.model.game.LevelDifficulty
import com.phamthang.base.ui.feature.game.GameActivity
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
        val levelStars = sharePref.getAllLevelStars(LevelCatalog.TOTAL_LEVELS)

        sagaMapAdapter = SagaMapAdapter(
            segments = segments,
            completedLevels = completed,
            currentLevel = currentLevel,
            levelStars = levelStars,
            lockUnplayedLevels = LOCK_UNPLAYED_LEVELS
        ) { item ->
            openGame(
                levelNumber = item.levelNumber,
                difficulty = item.difficulty,
                targetArrows = item.arrowCount
            )
        }

        binding.rvSagaMap.apply {
            layoutManager = LinearLayoutManager(requireContext(), RecyclerView.VERTICAL, false)
            setHasFixedSize(true)
            setItemViewCacheSize(4)
            adapter = sagaMapAdapter
            clearOnScrollListeners()
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    syncBackgroundScroll()
                }
            })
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
        binding.layoutLifePill.tap {
            DialogReward.newInstance(type = 1).safeShow(childFragmentManager)
        }

        binding.btnHomeSound.tap {
            val sharePref = baseActivity.sharePrefApp
            sharePref.isSoundEnabled = !sharePref.isSoundEnabled
            updateSoundButtonUi()
        }

        binding.btnHomeSettings.tap {
            findNavController().navigate(R.id.settingsFragment)
        }
    }

    private fun scrollToLevelSegment(levelNumber: Int) {
        if (segments.isEmpty()) return
        val segmentIndex = ((levelNumber - 1) / SagaMapBuilder.LEVELS_PER_SEGMENT)
            .coerceIn(0, segments.lastIndex)
        val layoutManager = binding.rvSagaMap.layoutManager as? LinearLayoutManager
        if (layoutManager != null) {
            layoutManager.scrollToPositionWithOffset(segmentIndex, 0)
        } else {
            binding.rvSagaMap.scrollToPosition(segmentIndex)
        }
        binding.rvSagaMap.post {
            if (isAdded) {
                syncBackgroundScroll()
            }
        }
    }

    private fun syncBackgroundScroll() {
        val rv = binding.rvSagaMap
        val lm = rv.layoutManager as? LinearLayoutManager ?: return
        val firstPos = lm.findFirstVisibleItemPosition()
        if (firstPos == RecyclerView.NO_POSITION) return
        val firstView = lm.findViewByPosition(firstPos) ?: return
        val itemHeight = firstView.height.takeIf { it > 0 } ?: return
        val offset = firstPos * itemHeight + (rv.paddingTop - firstView.top)
        binding.sagaMapBg.setScrollOffset(offset)
    }

    private fun refreshProgressUi() {
        val sharePref = baseActivity.sharePrefApp
        val completed = sharePref.getCompletedLevels()
        val currentLevel = sharePref.currentGameLevel.coerceIn(1, LevelCatalog.TOTAL_LEVELS)
        val levelStars = sharePref.getAllLevelStars(LevelCatalog.TOTAL_LEVELS)

        binding.tvHomeLives.text = sharePref.homeLives.toString()
        updateSoundButtonUi()
        sagaMapAdapter.updateProgress(completed, currentLevel, levelStars)
    }

    private fun updateSoundButtonUi() {
        val isSoundOn = baseActivity.sharePrefApp.isSoundEnabled
        binding.btnHomeSound.setImageResource(
            if (isSoundOn) R.drawable.ic_home_sound_on else R.drawable.ic_home_sound_off
        )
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
