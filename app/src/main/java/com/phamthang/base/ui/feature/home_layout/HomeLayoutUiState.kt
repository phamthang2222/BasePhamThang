package com.phamthang.base.ui.feature.home_layout

import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.LauncherSettings

/** Các lưới chọn được ở màn này. Lưới 5 cột chỉ chọn được trong Chỉnh sửa của launcher. */
enum class HomeGridOption(val rows: Int, val columns: Int = 4) {
    GRID_4_5(rows = 5),
    GRID_4_6(rows = 6),
    GRID_4_7(rows = 7);

    /** Lưới tương ứng trong launcher. */
    val gridSize: GridSize get() = GridSize(columns, rows)

    companion object {
        /** Lựa chọn ứng với [grid]; null nếu launcher đang dùng lưới 5 cột. */
        fun from(grid: GridSize): HomeGridOption? = entries.firstOrNull { it.gridSize == grid }
    }
}

/**
 * Trạng thái của màn Home layout, lấy từ cài đặt chung với launcher ([LauncherSettings]).
 *
 * @property selectedGrid lưới đang dùng; null khi launcher dùng lưới 5 cột, lúc đó không ô nào được đánh dấu.
 */
sealed interface HomeLayoutUiState {
    data object Loading : HomeLayoutUiState
    data class Ready(
        val selectedGrid: HomeGridOption?,
        val hideNavigation: Boolean,
        val autoArrange: Boolean,
        val hideAppName: Boolean,
        val flexibleTextSize: Boolean,
        val textSizePercent: Int
    ) : HomeLayoutUiState
}

/** Đổi cài đặt của launcher thành trạng thái để vẽ. */
fun LauncherSettings.toUiState(): HomeLayoutUiState.Ready = HomeLayoutUiState.Ready(
    selectedGrid = HomeGridOption.from(grid),
    hideNavigation = hideNavigation,
    autoArrange = autoArrange,
    hideAppName = hideAppName,
    flexibleTextSize = flexibleTextSize,
    textSizePercent = textSizePercent
)
