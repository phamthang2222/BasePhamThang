package com.phamthang.base.ui.feature.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.share_pref.SharePrefApp
import com.phamthang.base.ui.feature.game.engine.ArrowSolver
import com.phamthang.base.ui.feature.game.engine.CollisionDetector
import com.phamthang.base.model.game.Arrow
import com.phamthang.base.model.game.ArrowState
import com.phamthang.base.model.game.ArrowStyle
import com.phamthang.base.model.game.LevelCatalog
import com.phamthang.base.model.game.LevelDifficulty
import com.phamthang.base.model.game.LevelModel
import com.phamthang.base.repository.LevelRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.ArrayDeque
import javax.inject.Inject

@HiltViewModel
class GameViewModel @Inject constructor(
    private val levelRepository: LevelRepository,
    private val sharePrefApp: SharePrefApp
) : ViewModel() {

    private val _uiState = MutableStateFlow<GameUiState>(GameUiState.Idle)
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _actionResult = MutableSharedFlow<ArrowActionResult>(extraBufferCapacity = 32)
    val actionResult: SharedFlow<ArrowActionResult> = _actionResult.asSharedFlow()

    private var currentLevel: LevelModel? = null
    private var currentTargetArrows: Int? = null
    private var currentArrowStyle: ArrowStyle = ArrowStyle.CLASSIC
    private var lives: Int = 3
    private var hintCount: Int = 100
    private val undoStack = ArrayDeque<Arrow>()

    fun startLevel(
        levelNumber: Int,
        difficulty: LevelDifficulty,
        targetArrows: Int? = null,
        arrowStyle: ArrowStyle = sharePrefApp.arrowStyle
    ) {
        viewModelScope.launch {
            _uiState.value = GameUiState.Loading
            currentTargetArrows = targetArrows
            currentArrowStyle = arrowStyle
            val level = levelRepository.getLevel(levelNumber, difficulty, targetArrows, arrowStyle)
            currentLevel = level
            lives = 3
            hintCount = 100
            undoStack.clear()
            updatePlayingState()
        }
    }

    fun handleArrowClick(arrow: Arrow) {
        val level = currentLevel ?: return
        if (lives <= 0 ||
            arrow.state == ArrowState.EXITED ||
            arrow.state == ArrowState.MOVING ||
            arrow.state == ArrowState.BLOCKED_SHAKING
        ) return

        val collision = CollisionDetector.checkExit(
            targetArrow = arrow,
            activeArrows = level.arrows,
            boardWidth = level.gridWidth,
            boardHeight = level.gridHeight
        )

        if (collision.isBlocked) {
            lives = (lives - 1).coerceAtLeast(0)
            _actionResult.tryEmit(
                ArrowActionResult.Blocked(
                    arrow = arrow,
                    blockingArrow = collision.blockingArrow,
                    distanceToObstacle = collision.distanceToObstacle
                )
            )
            if (lives == 0) {
                _uiState.value = GameUiState.GameOver(level.levelNumber)
            } else {
                updatePlayingState()
            }
        } else {
            arrow.isGlowing = false
            arrow.state = ArrowState.MOVING
            undoStack.push(arrow)
            _actionResult.tryEmit(ArrowActionResult.Success(arrow))
            updatePlayingState()
        }
    }

    fun onArrowExitCompleted() {
        val level = currentLevel ?: return
        val cleared = level.arrows.count { it.state == ArrowState.EXITED }
        if (cleared >= level.totalArrowsCount) {
            val earnedStars = lives.coerceIn(1, 3)
            sharePrefApp.saveBestLevelStars(level.levelNumber, earnedStars)
            sharePrefApp.markLevelCompleted(level.levelNumber)
            _uiState.value = GameUiState.LevelCompleted(
                levelNumber = level.levelNumber,
                nextLevelNumber = level.levelNumber + 1,
                earnedStars = earnedStars
            )
        } else {
            updatePlayingState()
        }
    }

    fun continueWithExtraHeart() {
        if (currentLevel == null) return
        lives = 1
        updatePlayingState()
    }

    fun startNextLevel(): Boolean {
        val nextNumber = (currentLevel?.levelNumber ?: return false) + 1
        val nextItem = LevelCatalog.generate100Levels().firstOrNull { it.levelNumber == nextNumber }
            ?: return false
        startLevel(
            levelNumber = nextItem.levelNumber,
            difficulty = nextItem.difficulty,
            targetArrows = nextItem.arrowCount,
            arrowStyle = currentArrowStyle
        )
        return true
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val lastArrow = undoStack.pop()
        lastArrow.state = ArrowState.IDLE
        lastArrow.exitProgress = 0f
        lastArrow.shakeOffset = 0f
        lastArrow.hitFlashAlpha = 0f
        updatePlayingState()
    }

    fun useHint(): Arrow? {
        val level = currentLevel ?: return null
        if (hintCount <= 0) return null

        val hintArrow = ArrowSolver.findHint(
            arrows = level.arrows,
            boardWidth = level.gridWidth,
            boardHeight = level.gridHeight
        )

        if (hintArrow != null) {
            hintCount--
            hintArrow.isGlowing = true
            updatePlayingState()
        }
        return hintArrow
    }

    fun restart() {
        val level = currentLevel ?: return
        startLevel(level.levelNumber, level.difficulty, currentTargetArrows, currentArrowStyle)
    }

    private fun updatePlayingState() {
        val level = currentLevel ?: return
        val cleared = level.arrows.count { it.state == ArrowState.EXITED }
        _uiState.value = GameUiState.Playing(
            level = level,
            lives = lives,
            clearedCount = cleared,
            totalCount = level.totalArrowsCount,
            canUndo = undoStack.isNotEmpty(),
            hintCount = hintCount
        )
    }
}
