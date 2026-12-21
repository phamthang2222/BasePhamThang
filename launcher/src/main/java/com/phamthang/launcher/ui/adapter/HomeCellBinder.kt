package com.phamthang.launcher.ui.adapter

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.LayoutInflater
import android.view.View
import androidx.core.view.children
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherAppBinding
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.ui.LauncherHost
import com.phamthang.launcher.ui.PlacedApp
import com.phamthang.launcher.ui.widget.CellLayout
import kotlin.random.Random

/**
 * Gắn danh sách app vào một [CellLayout] (trang Home hoặc Dock).
 * Tái sử dụng view theo key của app để lúc kéo thả các icon trượt mượt thay vì bị tạo lại.
 */
class HomeCellBinder(private val host: LauncherHost) {

    fun bindPage(cellLayout: CellLayout, apps: List<PlacedApp>) {
        bind(
            cellLayout,
            apps.map { Cell(it.app, it.item.x, it.item.y, it.item.spanX, it.item.spanY) },
            CellStyle(showLabel = true, iconSize = host.pageIconSize, labelSize = host.pageLabelSize),
        )
    }

    fun bindDock(cellLayout: CellLayout, apps: List<LauncherApp>) {
        cellLayout.centerCount = apps.size
        val res = cellLayout.resources
        bind(
            cellLayout,
            apps.mapIndexed { index, app -> Cell(app, index, 0) },
            CellStyle(
                showLabel = false,
                iconSize = res.getDimensionPixelSize(R.dimen.launcher_dock_icon_size),
                labelSize = res.getDimension(R.dimen.launcher_label_size),
            ),
        )
    }

    private fun bind(cellLayout: CellLayout, cells: List<Cell>, style: CellStyle) {
        val existing = cellLayout.children.associateBy { keyOf(it) }
        val wanted = cells.map { it.app.key }.toSet()
        existing.forEach { (key, view) ->
            if (key == null || key !in wanted) {
                view.stopJiggle()
                cellLayout.removeView(view)
            }
        }
        cellLayout.updatePositions(animate = false) {
            cells.forEach { cell ->
                val view = existing[cell.app.key] ?: inflate(cellLayout)
                val params = view.layoutParams as CellLayout.LayoutParams
                params.cellX = cell.x
                params.cellY = cell.y
                params.spanX = cell.spanX
                params.spanY = cell.spanY
                if (view.parent == null) cellLayout.addView(view)
                bindContent(view, cell.app, style)
            }
        }
    }

    private fun inflate(cellLayout: CellLayout): View {
        val binding = ItemLauncherAppBinding.inflate(LayoutInflater.from(cellLayout.context), cellLayout, false)
        binding.root.layoutParams = CellLayout.LayoutParams(0, 0)
        binding.root.setTag(R.id.launcher_item_binding, binding)
        return binding.root
    }

    private fun bindContent(view: View, app: LauncherApp, style: CellStyle) {
        val binding = bindingOf(view) ?: return
        val showLabel = style.showLabel
        val iconParams = binding.ivIcon.layoutParams
        if (iconParams.width != style.iconSize || iconParams.height != style.iconSize) {
            iconParams.width = style.iconSize
            iconParams.height = style.iconSize
            binding.ivIcon.layoutParams = iconParams
        }
        if (binding.tvLabel.textSize != style.labelSize) {
            binding.tvLabel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, style.labelSize)
        }
        view.setTag(R.id.launcher_item_key, app.key)
        view.visibility = View.VISIBLE
        view.alpha = if (app.key == host.hiddenKey) 0f else 1f
        view.contentDescription = app.label
        binding.tvLabel.text = app.label
        binding.tvLabel.visibility = if (showLabel) View.VISIBLE else View.GONE
        binding.tvLabel.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (host.isNewApp(app.key)) R.drawable.bg_launcher_new_dot else 0, 0, 0, 0,
        )
        host.bindIcon(binding.ivIcon, app)

        val editing = host.isEditMode
        binding.ivRemove.visibility = if (editing) View.VISIBLE else View.GONE
        if (editing) view.startJiggle() else view.stopJiggle()

        // Nhấn giữ và kéo do DragController xử lý; ở đây chỉ nhận bấm.
        view.setOnClickListener { host.onAppClick(app, binding.ivIcon) }
        view.isLongClickable = false
        binding.ivRemove.setOnClickListener { host.onRemoveBadgeClick(app) }
    }

    /** Cỡ icon và chữ (px): trang Home co theo lưới, Dock giữ cỡ cố định. */
    private data class CellStyle(val showLabel: Boolean, val iconSize: Int, val labelSize: Float)

    private data class Cell(val app: LauncherApp, val x: Int, val y: Int, val spanX: Int = 1, val spanY: Int = 1)

    companion object {
        fun keyOf(view: View): String? = view.getTag(R.id.launcher_item_key) as? String

        fun bindingOf(view: View): ItemLauncherAppBinding? =
            view.getTag(R.id.launcher_item_binding) as? ItemLauncherAppBinding

        private const val JIGGLE_DURATION = 110L
        private const val JIGGLE_VARIATION = 40L

        private fun View.startJiggle() {
            val running = getTag(R.id.launcher_jiggle_animator) as? ObjectAnimator
            if (running?.isRunning == true) return
            val container = bindingOf(this)?.iconContainer ?: return
            val angle = resources.getInteger(R.integer.launcher_jiggle_degrees).toFloat() / 10f
            val animator = ObjectAnimator.ofFloat(container, View.ROTATION, -angle, angle).apply {
                duration = JIGGLE_DURATION + Random.nextLong(JIGGLE_VARIATION)
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                startDelay = Random.nextLong(JIGGLE_VARIATION)
                start()
            }
            setTag(R.id.launcher_jiggle_animator, animator)
        }

        private fun View.stopJiggle() {
            (getTag(R.id.launcher_jiggle_animator) as? ObjectAnimator)?.cancel()
            setTag(R.id.launcher_jiggle_animator, null)
            bindingOf(this)?.iconContainer?.rotation = 0f
        }
    }
}
