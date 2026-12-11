package com.phamthang.base.ui.feature.game.model

data class LevelItem(
    val levelNumber: Int,
    val difficulty: LevelDifficulty,
    val arrowCount: Int,
    val customName: String? = null,
    val boardShape: BoardShape = BoardShape.forLevel(levelNumber, difficulty)
)

object LevelCatalog {

    const val TOTAL_LEVELS = 100

    /**
     * Generates 100 progressive levels across 6 difficulty tiers:
     * EASY (1..20), MEDIUM (21..40), HARD (41..60), SUPER_HARD (61..80),
     * HELL (81..97), IMPOSSIBLE (98..100: Abyss, Oblivion, Singularity).
     */
    fun generate100Levels(): List<LevelItem> {
        return (1..TOTAL_LEVELS).map { level ->
            val (difficulty, arrowCount) = when {
                level <= 20 -> {
                    val count = 8 + ((level - 1) * 8) / 19
                    LevelDifficulty.EASY to count
                }
                level <= 40 -> {
                    val count = 18 + ((level - 21) * 12) / 19
                    LevelDifficulty.MEDIUM to count
                }
                level <= 60 -> {
                    val count = 32 + ((level - 41) * 14) / 19
                    LevelDifficulty.HARD to count
                }
                level <= 80 -> {
                    val count = 56 + ((level - 61) * 18) / 19
                    LevelDifficulty.SUPER_HARD to count
                }
                level <= 97 -> {
                    val count = 78 + ((level - 81) * 20) / 16
                    LevelDifficulty.HELL to count
                }
                else -> {
                    val count = when (level) {
                        98 -> 105
                        99 -> 112
                        else -> 120
                    }
                    LevelDifficulty.IMPOSSIBLE to count
                }
            }
            LevelItem(
                levelNumber = level,
                difficulty = difficulty,
                arrowCount = arrowCount,
                customName = customNameForLevel(level, difficulty)
            )
        }
    }

    fun customNameForLevel(levelNumber: Int, difficulty: LevelDifficulty): String? {
        if (difficulty != LevelDifficulty.IMPOSSIBLE) return null
        return when (levelNumber) {
            98 -> "Abyss"
            99 -> "Oblivion"
            100 -> "Singularity"
            else -> null
        }
    }
}
