package com.phamthang.launcher.presentation.home.adapter

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherAppBinding
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.presentation.home.contract.LauncherHost
import kotlin.random.Random

/**
 * KHÔNG CÒN DÙNG: có thể xoá file này.
 * Trang Home và Dock nay dùng [HomeCellBinder], tìm kiếm dùng LibrarySearchAdapter, folder dùng LibraryFolderAdapter.
 */
internal class AppIconAdapter(
    private val host: LauncherHost,
    private val showLabel: Boolean = true,
    private val allowEditBadge: Boolean = true,
) : RecyclerView.Adapter<AppIconAdapter.AppViewHolder>() {

    private val items = mutableListOf<LauncherApp>()

    /** Chiều cao mỗi ô; <= 0 thì để wrap_content. */
    var cellHeight: Int = 0

    /** Chỉ cập nhật phần thay đổi (DiffUtil) để gõ tìm kiếm hay đổi bố cục không vẽ lại toàn bộ lưới. */
    fun submit(apps: List<LauncherApp>) {
        if (apps == items) return
        val old = items.toList()
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = old.size
            override fun getNewListSize(): Int = apps.size
            override fun areItemsTheSame(oldPosition: Int, newPosition: Int): Boolean =
                sameItem(old[oldPosition], apps[newPosition])
            override fun areContentsTheSame(oldPosition: Int, newPosition: Int): Boolean =
                old[oldPosition] == apps[newPosition]
        })
        items.clear()
        items.addAll(apps)
        diff.dispatchUpdatesTo(this)
    }

    private fun sameItem(old: LauncherApp, new: LauncherApp): Boolean = old.key == new.key

    fun currentKeys(): List<String> = items.map { it.key }

    fun moveItem(from: Int, to: Int) {
        if (from !in items.indices || to !in items.indices || from == to) return
        val moved = items.removeAt(from)
        items.add(to, moved)
        notifyItemMoved(from, to)
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val binding = ItemLauncherAppBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return AppViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun onViewRecycled(holder: AppViewHolder) {
        super.onViewRecycled(holder)
        holder.stopJiggle()
    }

    inner class AppViewHolder(private val binding: ItemLauncherAppBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private var jiggle: ObjectAnimator? = null

        fun bind(app: LauncherApp) {
            if (cellHeight > 0) {
                binding.root.layoutParams = binding.root.layoutParams.apply { height = cellHeight }
            }
            binding.tvLabel.text = app.label
            binding.tvLabel.visibility = if (showLabel) View.VISIBLE else View.GONE
            binding.tvLabel.setCompoundDrawablesRelativeWithIntrinsicBounds(
                if (host.isNewApp(app.key)) R.drawable.bg_launcher_new_dot else 0, 0, 0, 0,
            )
            binding.root.contentDescription = app.label
            host.bindIcon(binding.ivIcon, app)

            val editing = host.isEditMode && allowEditBadge
            binding.ivRemove.visibility = if (editing) View.VISIBLE else View.GONE
            if (editing) startJiggle() else stopJiggle()

            binding.root.setOnClickListener { host.onAppClick(app, binding.ivIcon) }
            if (host.isEditMode) {
                // Để ItemTouchHelper nhận long press và bắt đầu kéo thả.
                binding.root.setOnLongClickListener(null)
                binding.root.isLongClickable = false
            } else {
                binding.root.setOnLongClickListener {
                    host.onAppLongClick(app, binding.ivIcon)
                    true
                }
            }
            binding.ivRemove.setOnClickListener { host.onRemoveBadgeClick(app) }
        }

        private fun startJiggle() {
            if (jiggle?.isStarted == true) return
            jiggle?.cancel()
            val angle = binding.root.resources.getInteger(R.integer.launcher_jiggle_degrees).toFloat() / 10f
            jiggle = ObjectAnimator.ofFloat(binding.iconContainer, "rotation", -angle, angle).apply {
                duration = JIGGLE_DURATION + Random.nextLong(JIGGLE_VARIATION)
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                startDelay = Random.nextLong(JIGGLE_VARIATION)
                start()
            }
        }

        fun stopJiggle() {
            jiggle?.cancel()
            jiggle = null
            binding.iconContainer.rotation = 0f
        }
    }

    private companion object {
        const val JIGGLE_DURATION = 110L
        const val JIGGLE_VARIATION = 40L
    }
}
