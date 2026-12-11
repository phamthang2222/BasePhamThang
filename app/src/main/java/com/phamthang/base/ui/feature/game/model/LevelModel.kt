package com.phamthang.base.ui.feature.game.model

enum class LevelDifficulty(val displayName: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard"),
    SUPER_HARD("Super Hard"),
    HELL("Hell"),
    IMPOSSIBLE("Impossible")
}

data class LevelModel(
    val levelNumber: Int,
    val title: String,
    val difficulty: LevelDifficulty,
    val gridWidth: Float,
    val gridHeight: Float,
    val arrows: List<Arrow>,
    val allowPanZoom: Boolean = false,
    val boardShape: BoardShape = BoardShape.RECTANGLE
) {
    val totalArrowsCount: Int get() = arrows.size
}
