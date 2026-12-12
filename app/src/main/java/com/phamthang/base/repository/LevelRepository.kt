package com.phamthang.base.repository

import com.phamthang.base.model.game.ArrowState
import com.phamthang.base.model.game.ArrowStyle
import com.phamthang.base.model.game.LevelDifficulty
import com.phamthang.base.model.game.LevelModel
import com.phamthang.base.ui.feature.game.engine.ProceduralLevelGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2

@Singleton
class LevelRepository @Inject constructor() {

    // In-memory cache: Stores generated level blueprints so restarts/revisits take 0ms
    private val levelCache = ConcurrentHashMap<String, LevelModel>()

    /**
     * Retrieves a guaranteed 100% solvable level with the requested color style.
     * Runs on Dispatchers.Default (background thread) so the UI thread is never blocked.
     */
    suspend fun getLevel(
        levelNumber: Int,
        difficulty: LevelDifficulty,
        targetArrows: Int? = null,
        arrowStyle: ArrowStyle = ArrowStyle.CLASSIC
    ): LevelModel = withContext(Dispatchers.Default) {
        val cacheKey = "${difficulty.name}_${levelNumber}_${targetArrows ?: "default"}"
        val cached = levelCache[cacheKey]

        if (cached != null) {
            return@withContext cloneFresh(cached, arrowStyle)
        }

        val generated = ProceduralLevelGenerator.generateLevel(levelNumber, difficulty, targetArrows)
        levelCache[cacheKey] = generated
        cloneFresh(generated, arrowStyle)
    }

    private fun cloneFresh(level: LevelModel, arrowStyle: ArrowStyle): LevelModel {
        val cx = level.gridWidth / 2f - 0.5f
        val cy = level.gridHeight / 2f - 0.5f
        return level.copy(
            arrows = level.arrows.map { arrow ->
                val head = arrow.headPoint
                val angle = atan2((head.y - cy).toDouble(), (head.x - cx).toDouble())
                arrow.copy(
                    colorHex = arrowStyle.colorForAngle(angle),
                    state = ArrowState.IDLE,
                    isGlowing = false,
                    exitProgress = 0f,
                    shakeOffset = 0f,
                    hitFlashAlpha = 0f,
                    blockedTargetDistance = 0.35f
                )
            }
        )
    }
}