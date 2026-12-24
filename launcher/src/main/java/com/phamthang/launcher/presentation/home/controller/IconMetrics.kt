package com.phamthang.launcher.presentation.home.controller

import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ActivityLauncherBinding
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.LauncherSettings
import kotlin.math.ceil

/**
 * Cỡ icon và cỡ chữ tên app trên màn Home. Lưới càng nhiều ô thì icon càng nhỏ, để vừa một ô.
 * Trang Home và Dock dùng chung cỡ này nên đổi lưới là cả hai đổi theo. Chiều cao Dock thì giữ nguyên
 * (launcher_dock_row_height), vì cỡ icon lại tính từ phần màn hình còn lại phía trên Dock.
 *
 * Cỡ chữ có hai kiểu ([LauncherSettings.flexibleTextSize]): tự co theo icon, hoặc cố định theo phần trăm đã chọn.
 */
internal class IconMetrics(private val binding: ActivityLauncherBinding) {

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
     * Tính lại theo [grid], cỡ chữ trong [settings] và kích thước vùng trang hiện tại: icon không lớn hơn
     * cỡ chuẩn, và vừa với chiều rộng, chiều cao của một ô (trừ phần đệm và tên app). Trả về true nếu cỡ thay đổi.
     */
    fun update(grid: GridSize, settings: LauncherSettings): Boolean {
        val fixedLabelSize = if (settings.flexibleTextSize) null else baseLabelSize * settings.textSizePercent / 100f
        // Phần đệm của ô đã tính sẵn chỗ cho chữ cỡ chuẩn; chữ to hơn thì icon nhường thêm chừng đó.
        val extraLabelHeight = ((fixedLabelSize ?: baseLabelSize) - baseLabelSize).coerceAtLeast(0f) * LABEL_LINE_HEIGHT
        val newIconSize = iconSizeFor(grid, ceil(extraLabelHeight).toInt())
        val newLabelSize = fixedLabelSize ?: (baseLabelSize * newIconSize / baseIconSize)
            .coerceAtLeast(resources.getDimension(R.dimen.launcher_label_min_size))
        if (newIconSize == iconSize && newLabelSize == labelSize) return false
        iconSize = newIconSize
        labelSize = newLabelSize
        return true
    }

    private fun iconSizeFor(grid: GridSize, extraLabelHeight: Int): Int {
        val width = binding.vpPages.width - 2 * resources.getDimensionPixelSize(R.dimen.launcher_page_padding)
        val height = binding.vpPages.height - binding.dockArea.height
        // Màn hình chưa đo xong: dùng tạm cỡ chuẩn.
        if (width <= 0 || height <= 0) return baseIconSize
        val byWidth = width / grid.columns - resources.getDimensionPixelSize(R.dimen.launcher_icon_cell_chrome_h)
        val byHeight = height / grid.rows - resources.getDimensionPixelSize(R.dimen.launcher_icon_cell_chrome_v) -
            extraLabelHeight
        return minOf(baseIconSize, byWidth, byHeight)
            .coerceAtLeast(resources.getDimensionPixelSize(R.dimen.launcher_icon_min_size))
    }

    private companion object {
        /** Chiều cao một dòng chữ so với cỡ chữ. */
        const val LABEL_LINE_HEIGHT = 1.2f
    }
}
