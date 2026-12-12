package com.phamthang.base.ui.feature.game

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityGameBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.model.game.LevelDifficulty
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class GameActivity : BaseActivity<GameViewModel, ActivityGameBinding>() {

    companion object {
        const val KEY_LEVEL_NUMBER = "key_level_number"
        const val KEY_DIFFICULTY = "key_difficulty"
        const val KEY_TARGET_ARROWS = "key_target_arrows"
    }

    override fun createViewModel(): Class<GameViewModel> = GameViewModel::class.java

    override fun getViewDataBinding(): ActivityGameBinding = ActivityGameBinding.inflate(layoutInflater)

    override fun initView() {
        enableEdgeToEdge()

        val levelNumber = intent.getIntExtra(KEY_LEVEL_NUMBER, 7)
        val difficultyStr = intent.getStringExtra(KEY_DIFFICULTY) ?: LevelDifficulty.EASY.name
        val difficulty = try {
            LevelDifficulty.valueOf(difficultyStr)
        } catch (e: Exception) {
            LevelDifficulty.EASY
        }
        val targetArrows = intent.getIntExtra(KEY_TARGET_ARROWS, -1).takeIf { it > 0 }

        setupClickListeners()
        setupGameCanvas()

        binding.gameCanvasView.setArrowSpeed(sharePrefApp.arrowSpeed)
        binding.gameCanvasView.setExitSparkleEnabled(sharePrefApp.isExitSparkleEnabled)
        binding.gameCanvasView.setExitEffectTheme(sharePrefApp.exitEffectTheme)
        viewModel.startLevel(
            levelNumber = levelNumber,
            difficulty = difficulty,
            targetArrows = targetArrows,
            arrowStyle = sharePrefApp.arrowStyle
        )
    }

    private fun setupClickListeners() {
        binding.btnBack.tap {
            finish()
        }

        binding.btnUndo.tap {
            viewModel.undo()
            binding.gameCanvasView.invalidate()
            binding.minimapView.invalidate()
        }

        binding.btnHint.tap {
            val hint = viewModel.useHint()
            if (hint != null) {
                binding.gameCanvasView.focusOnArrow(hint)
            } else {
                Toast.makeText(this, "No hints available or no free arrow!", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnRestart.tap {
            viewModel.restart()
        }
    }

    private fun setupGameCanvas() {
        binding.gameCanvasView.onArrowClicked = { arrow ->
            viewModel.handleArrowClick(arrow)
        }

        binding.gameCanvasView.onViewportChanged = { viewport, board ->
            binding.minimapView.updateViewport(viewport, board)
        }
    }

    override fun bindViewModel() {
        lifecycleScope.launch {
            viewModel.uiState.collectLatest { state ->
                renderState(state)
            }
        }

        lifecycleScope.launch {
            viewModel.actionResult.collect { result ->
                handleActionResult(result)
            }
        }
    }

    private fun renderState(state: GameUiState) {
        when (state) {
            is GameUiState.Idle, GameUiState.Loading -> {
                showLoading()
            }

            is GameUiState.Playing -> {
                hideLoading()
                val level = state.level

                binding.tvLevelTitle.text = level.title
                binding.tvDifficultyBadge.text = level.difficulty.displayName
                when (level.difficulty) {
                    LevelDifficulty.EASY -> binding.tvDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_easy)
                    LevelDifficulty.MEDIUM -> binding.tvDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_medium)
                    LevelDifficulty.HARD -> binding.tvDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_hard)
                    LevelDifficulty.SUPER_HARD -> binding.tvDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_super_hard)
                    LevelDifficulty.HELL -> binding.tvDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_hell)
                    LevelDifficulty.IMPOSSIBLE -> binding.tvDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_impossible)
                }

                // Hearts
                updateHearts(state.lives)

                // Progress
                binding.tvProgressFraction.text = "${state.clearedCount}/${state.totalCount}"
                val progressPercent = if (state.totalCount > 0) (state.clearedCount * 100) / state.totalCount else 0
                binding.pbLevelProgress.progress = progressPercent

                // Undo & Hint Badges
                binding.tvUndoBadge.visibility = if (state.canUndo) View.VISIBLE else View.GONE
                binding.tvHintBadge.text = state.hintCount.toString()
                binding.tvHintBadge.visibility = if (state.hintCount > 0) View.VISIBLE else View.GONE

                // Minimap visibility
                binding.minimapView.visibility = if (level.allowPanZoom) View.VISIBLE else View.GONE

                // Set level data to views if changed
                binding.gameCanvasView.setLevel(level)
                binding.minimapView.setLevel(level)
            }

            is GameUiState.LevelCompleted -> {
                hideLoading()
                Toast.makeText(this, "🎉 Level ${state.levelNumber} Completed!", Toast.LENGTH_LONG).show()
            }

            is GameUiState.GameOver -> {
                hideLoading()
                Toast.makeText(this, "💔 Out of lives! Try again.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateHearts(lives: Int) {
        binding.ivHeart1.setImageResource(if (lives >= 1) R.drawable.ic_game_heart_filled else R.drawable.ic_game_heart_empty)
        binding.ivHeart2.setImageResource(if (lives >= 2) R.drawable.ic_game_heart_filled else R.drawable.ic_game_heart_empty)
        binding.ivHeart3.setImageResource(if (lives >= 3) R.drawable.ic_game_heart_filled else R.drawable.ic_game_heart_empty)
    }

    private fun handleActionResult(result: ArrowActionResult) {
        when (result) {
            is ArrowActionResult.Success -> {
                binding.gameCanvasView.animateExit(result.arrow) {
                    viewModel.onArrowExitCompleted()
                    binding.minimapView.invalidate()
                }
            }

            is ArrowActionResult.Blocked -> {
                triggerHapticFeedback()
                binding.gameCanvasView.animateBlocked(
                    arrow = result.arrow,
                    blockingArrow = result.blockingArrow,
                    distanceToObstacle = result.distanceToObstacle
                )
            }
        }
    }

    private fun triggerHapticFeedback() {
        try {
            val vibrator = ContextCompat.getSystemService(this, Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(80)
            }
        } catch (_: Exception) {
        }
    }
}
