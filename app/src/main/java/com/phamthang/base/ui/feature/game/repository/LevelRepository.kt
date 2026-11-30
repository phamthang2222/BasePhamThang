package com.phamthang.base.ui.feature.game.repository

import com.phamthang.base.ui.feature.game.engine.ProceduralLevelGenerator
import com.phamthang.base.ui.feature.game.model.ArrowState
import com.phamthang.base.ui.feature.game.model.LevelDifficulty
import com.phamthang.base.ui.feature.game.model.LevelModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LevelRepository @Inject constructor() {

    // In-memory cache: Stores generated level blueprints so restarts/revisits take 0ms
    private val levelCache = ConcurrentHashMap<String, LevelModel>()

    /**
     * Retrieves a guaranteed 100% solvable level.
     * Runs on Dispatchers.Default (background thread) so the UI thread is never blocked.
     */
    suspend fun getLevel(levelNumber: Int, difficulty: LevelDifficulty): LevelModel = withContext(Dispatchers.Default) {
        val cacheKey = "${difficulty.name}_$levelNumber"
        val cached = levelCache[cacheKey]

        if (cached != null) {
            // Return a fresh cloned copy with reset arrow states
            return@withContext cached.copy(
                arrows = cached.arrows.map {
                    it.copy(
                        state = ArrowState.IDLE,
                        isGlowing = false,
                        exitProgress = 0f,
                        shakeOffset = 0f
                    )
                }
            )
        }

        val generated = ProceduralLevelGenerator.generateLevel(levelNumber, difficulty)
        levelCache[cacheKey] = generated
        generated
    }
}
