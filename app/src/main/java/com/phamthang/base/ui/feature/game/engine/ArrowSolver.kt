package com.phamthang.base.ui.feature.game.engine

import com.phamthang.base.ui.feature.game.model.Arrow
import com.phamthang.base.ui.feature.game.model.ArrowState

object ArrowSolver {

    /**
     * Returns a list of arrows that can exit immediately without colliding.
     */
    fun findSolvableArrows(
        arrows: List<Arrow>,
        boardWidth: Float,
        boardHeight: Float
    ): List<Arrow> {
        val activeArrows = arrows.filter { it.state != ArrowState.EXITED }
        return activeArrows.filter { arrow ->
            !CollisionDetector.checkExit(arrow, activeArrows, boardWidth, boardHeight).isBlocked
        }
    }

    /**
     * Returns one arrow that can be freed right now as a hint.
     */
    fun findHint(
        arrows: List<Arrow>,
        boardWidth: Float,
        boardHeight: Float
    ): Arrow? {
        val solvable = findSolvableArrows(arrows, boardWidth, boardHeight)
        return solvable.firstOrNull()
    }

    data class SimulationResult(
        val isSolved: Boolean,
        val clearedIds: List<String>,
        val stuckIds: List<String>
    )

    /**
     * Simulates solving the level step-by-step.
     * Returns whether solved, the cleared IDs, and the exact deadlocked IDs if stuck.
     */
    fun simulate(
        arrows: List<Arrow>,
        boardWidth: Float,
        boardHeight: Float
    ): SimulationResult {
        val testArrows = arrows.map { it.copy() }
        val cleared = mutableListOf<String>()
        val total = testArrows.size

        while (cleared.size < total) {
            val solvable = findSolvableArrows(testArrows, boardWidth, boardHeight)
            if (solvable.isEmpty()) {
                val stuck = testArrows.filter { it.state != ArrowState.EXITED }.map { it.id }
                return SimulationResult(isSolved = false, clearedIds = cleared, stuckIds = stuck)
            }
            val next = solvable.first()
            next.state = ArrowState.EXITED
            cleared.add(next.id)
        }

        return SimulationResult(isSolved = true, clearedIds = cleared, stuckIds = emptyList())
    }

    /**
     * Verifies if the level can be 100% solved from start to finish.
     * Returns the step-by-step solution list of arrow IDs, or null if deadlocked.
     */
    fun solvePath(
        arrows: List<Arrow>,
        boardWidth: Float,
        boardHeight: Float
    ): List<String>? {
        val sim = simulate(arrows, boardWidth, boardHeight)
        return if (sim.isSolved) sim.clearedIds else null
    }

    /**
     * Checks if the level has a guaranteed 100% solution.
     */
    fun is100PercentSolvable(
        arrows: List<Arrow>,
        boardWidth: Float,
        boardHeight: Float
    ): Boolean {
        return solvePath(arrows, boardWidth, boardHeight) != null
    }
}
