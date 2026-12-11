package com.phamthang.base.ui.feature.home.framgent_home.adapter

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemSagaSegmentBinding
import com.phamthang.base.databinding.LayoutSagaNodeBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.ui.feature.game.model.LevelDifficulty
import com.phamthang.base.ui.feature.game.model.LevelItem
import com.phamthang.base.ui.feature.home.framgent_home.model.SagaSegment

class SagaMapAdapter(
    private val segments: List<SagaSegment>,
    private var completedLevels: Set<Int>,
    private var currentLevel: Int,
    private val lockUnplayedLevels: Boolean = false,
    private val onLevelClick: (LevelItem) -> Unit
) : RecyclerView.Adapter<SagaMapAdapter.SegmentViewHolder>() {

    private val activePulseAnimators = mutableMapOf<View, AnimatorSet>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SegmentViewHolder {
        val binding = ItemSagaSegmentBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        val segmentHeight = parent.height.takeIf { it > 0 }
            ?: parent.measuredHeight.takeIf { it > 0 }
            ?: parent.resources.displayMetrics.heightPixels
        binding.root.layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            segmentHeight
        )
        return SegmentViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SegmentViewHolder, position: Int) {
        holder.bind(segments[position])
    }

    override fun getItemCount(): Int = segments.size

    override fun onViewRecycled(holder: SegmentViewHolder) {
        super.onViewRecycled(holder)
        holder.clearPulseAnimations()
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        activePulseAnimators.values.forEach { it.cancel() }
        activePulseAnimators.clear()
    }

    fun updateProgress(completedLevels: Set<Int>, currentLevel: Int) {
        this.completedLevels = completedLevels
        this.currentLevel = currentLevel
        notifyDataSetChanged()
    }

    inner class SegmentViewHolder(
        private val binding: ItemSagaSegmentBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val nodeBindings = listOf(
            binding.node1,
            binding.node2,
            binding.node3,
            binding.node4,
            binding.node5
        )

        fun bind(segment: SagaSegment) {
            Glide.with(binding.ivSegmentBg)
                .load(segment.bgResId)
                .into(binding.ivSegmentBg)

            binding.sagaPathOverlay.apply {
                showBottomTail = !segment.isFirstSegment
                showTopHead = !segment.isLastSegment
                setBiomeGradient(
                    bottomGlowColor = segment.bottomGlowColor,
                    topGlowColor = segment.topGlowColor,
                    bottomDashColor = segment.bottomDashColor,
                    topDashColor = segment.topDashColor
                )
            }

            nodeBindings.forEachIndexed { index, nodeBinding ->
                val level = segment.levels.getOrNull(index)
                if (level == null) {
                    stopPulse(nodeBinding.viewPulseRing)
                    nodeBinding.root.visibility = View.INVISIBLE
                } else {
                    nodeBinding.root.visibility = View.VISIBLE
                    bindNode(nodeBinding, level)
                }
            }
        }

        fun clearPulseAnimations() {
            nodeBindings.forEach { stopPulse(it.viewPulseRing) }
        }

        private fun bindNode(nodeBinding: LayoutSagaNodeBinding, level: LevelItem) {
            val context = nodeBinding.root.context
            val isCompleted = level.levelNumber in completedLevels
            val isCurrent = level.levelNumber == currentLevel
            val isLocked = lockUnplayedLevels && level.levelNumber > currentLevel && !isCompleted

            nodeBinding.tvNodeNumber.text = level.levelNumber.toString()
            nodeBinding.tvNodeNumber.setBackgroundResource(difficultyBadgeRes(level.difficulty))
            nodeBinding.ivCompletedCheck.isVisible = isCompleted
            nodeBinding.root.alpha = if (isLocked) 0.55f else 1.0f

            val labelText = level.customName ?: tierBoundaryLabel(level.levelNumber, level.difficulty)
            if (labelText != null) {
                nodeBinding.tvNodeLabel.text = labelText
                nodeBinding.tvNodeLabel.isVisible = true
            } else {
                nodeBinding.tvNodeLabel.isVisible = false
            }

            if (isCurrent) {
                startPulse(nodeBinding.viewPulseRing)
            } else {
                stopPulse(nodeBinding.viewPulseRing)
            }

            nodeBinding.tvNodeNumber.tap {
                if (isLocked) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.level_locked_toast, currentLevel),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    onLevelClick(level)
                }
            }
        }

        private fun startPulse(pulseView: View) {
            stopPulse(pulseView)
            pulseView.isVisible = true
            pulseView.scaleX = 0.95f
            pulseView.scaleY = 0.95f
            pulseView.alpha = 0.85f

            val scaleX = ObjectAnimator.ofFloat(pulseView, View.SCALE_X, 0.95f, 1.26f).apply {
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.RESTART
            }
            val scaleY = ObjectAnimator.ofFloat(pulseView, View.SCALE_Y, 0.95f, 1.26f).apply {
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.RESTART
            }
            val alpha = ObjectAnimator.ofFloat(pulseView, View.ALPHA, 0.85f, 0.10f).apply {
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.RESTART
            }
            val animatorSet = AnimatorSet().apply {
                duration = 1100L
                playTogether(scaleX, scaleY, alpha)
                start()
            }
            activePulseAnimators[pulseView] = animatorSet
        }

        private fun stopPulse(pulseView: View) {
            activePulseAnimators.remove(pulseView)?.cancel()
            pulseView.isVisible = false
            pulseView.scaleX = 1f
            pulseView.scaleY = 1f
            pulseView.alpha = 1f
        }

        private fun difficultyBadgeRes(difficulty: LevelDifficulty): Int = when (difficulty) {
            LevelDifficulty.EASY -> R.drawable.bg_node_easy
            LevelDifficulty.MEDIUM -> R.drawable.bg_node_medium
            LevelDifficulty.HARD -> R.drawable.bg_node_hard
            LevelDifficulty.SUPER_HARD -> R.drawable.bg_node_super_hard
            LevelDifficulty.HELL -> R.drawable.bg_node_hell
            LevelDifficulty.IMPOSSIBLE -> R.drawable.bg_node_impossible
        }

        private fun tierBoundaryLabel(levelNumber: Int, difficulty: LevelDifficulty): String? =
            when (levelNumber) {
                1, 21, 41, 61, 81 -> difficulty.displayName
                else -> null
            }
    }
}
