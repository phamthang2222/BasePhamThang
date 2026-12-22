package com.phamthang.launcher.ui.controller

import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ActivityLauncherBinding
import com.phamthang.launcher.model.GridSize

/**
 * Cỡ icon và cỡ chữ tên app trên màn Home. Lưới càng nhiều ô thì icon càng nhỏ, để vừa một ô.
 * Trang Home và Dock dùng chung cỡ này nên đổi lưới là cả hai đổi theo. Chiều cao Dock thì giữ nguyên
 * (launcher_dock_row_height), vì cỡ icon lại tính từ phần màn hình còn lại phía trên Dock.
 */
class IconMetrics(private val binding: ActivityLauncherBinding) {

    private val resources = binding.root.resources
    private val baseIconSize = resources.getDimensionPixelSize(R.dimen.launcher_icon_size)
    private val baseLabelSize = resources.getDimension(R.dimen.launcher_label_size)

    /** Cạnh icon, theo px. */
    var iconSize: Int = baseIconSize
        private set

    /** Cỡ chữ tên app, theo px. */
    var labelSize: Float = baseLabelSize
        private set

    /**
     * Tính lại theo [grid] và kích thước vùng trang hiện tại: không lớn hơn cỡ chuẩn, và vừa với
     * chiều rộng, chiều cao của một ô (trừ phần đệm và tên app). Trả về true nếu cỡ thay đổi.
     */
    fun update(grid: GridSize): Boolean {
        val newIconSize = iconSizeFor(grid)
        val newLabelSize = (baseLabelSize * newIconSize / baseIconSize)
            .coerceAtLeast(resources.getDimension(R.dimen.launcher_label_min_size))
        if (newIconSize == iconSize && newLabelSize == labelSize) return false
        iconSize = newIconSize
        labelSize = newLabelSize
        return true
    }

    private fun iconSizeFor(grid: GridSize): Int {
        val width = binding.vpPages.width - 2 * resources.getDimensionPixelSize(R.dimen.launcher_page_padding)
        val height = binding.vpPages.height - binding.dockArea.height
        // Màn hình chưa đo xong: dùng tạm cỡ chuẩn.
        if (width <= 0 || height <= 0) return baseIconSize
        val byWidth = width / grid.columns - resources.getDimensionPixelSize(R.dimen.launcher_icon_cell_chrome_h)
        val byHeight = height / grid.rows - resources.getDimensionPixelSize(R.dimen.launcher_icon_cell_chrome_v)
        return minOf(baseIconSize, byWidth, byHeight)
            .coerceAtLeast(resources.getDimensionPixelSize(R.dimen.launcher_icon_min_size))
    }
}
