package com.phamthang.base.ui.feature.home_layout

enum class HomeGridOption(val rows: Int, val columns: Int = 4) {
    GRID_4_5(rows = 5),
    GRID_4_6(rows = 6),
    GRID_4_7(rows = 7)
}

data class HomeLayoutUiState(
    val selectedGrid: HomeGridOption = HomeGridOption.GRID_4_5,
    val hideNavigation: Boolean = false,
    val autoArrange: Boolean = false,
    val hideAppName: Boolean = false,
    val flexibleTextSize: Boolean = true,
    val textSizePercent: Int = 100
)
