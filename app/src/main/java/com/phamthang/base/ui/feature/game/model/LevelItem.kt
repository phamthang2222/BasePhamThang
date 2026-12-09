package com.phamthang.base.ui.feature.game.model

data class LevelItem(
    val levelNumber: Int,
    val difficulty: LevelDifficulty,
    val arrowCount: Int,
    val boardShape: BoardShape = BoardShape.forLevel(levelNumber, difficulty)
)

object LevelCatalog {

    const val TOTAL_LEVELS = 100

    /**
     * Generates 100 progressive levels across EASY (1..30), MEDIUM (31..65), and HARD (66..100).
     */
    fun generate100Levels(): List<LevelItem> {
        return (1..TOTAL_LEVELS).map { level ->
            val (difficulty, arrowCount) = when {
                level <= 30 -> {
                    val count = 8 + ((level - 1) * 10) / 29
                    LevelDifficulty.EASY to count
                }
                level <= 65 -> {
                    val count = 20 + ((level - 31) * 18) / 34
                    LevelDifficulty.MEDIUM to count
                }
                else -> {
                    val count = 42 + ((level - 66) * 28) / 34
                    LevelDifficulty.HARD to count
                }
            }
            LevelItem(
                levelNumber = level,
                difficulty = difficulty,
                arrowCount = arrowCount
            )
        }
    }
}
