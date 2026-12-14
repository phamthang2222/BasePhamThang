package com.phamthang.base.ui.feature.game

import com.phamthang.base.model.game.Arrow
import com.phamthang.base.model.game.LevelModel

sealed interface GameUiState {
    object Idle : GameUiState
    object Loading : GameUiState

    data class Playing(
        val level: LevelModel,
        val lives: Int,
        val clearedCount: Int,
        val totalCount: Int,
        val canUndo: Boolean,
        val hintCount: Int
    ) : GameUiState

    data class LevelCompleted(
        val levelNumber: Int,
        val nextLevelNumber: Int,
        val earnedStars: Int
    ) : GameUiState

    data class GameOver(
        val levelNumber: Int
    ) : GameUiState
}

sealed interface ArrowActionResult {
    data class Success(val arrow: Arrow) : ArrowActionResult
    data class Blocked(
        val arrow: Arrow,
        val blockingArrow: Arrow?,
        val distanceToObstacle: Float
    ) : ArrowActionResult
}
