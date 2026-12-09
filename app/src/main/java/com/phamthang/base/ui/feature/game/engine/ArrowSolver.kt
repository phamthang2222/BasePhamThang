package com.phamthang.base.ui.feature.game.engine

import com.phamthang.base.ui.feature.game.model.Arrow
import com.phamthang.base.ui.feature.game.model.ArrowState
import kotlin.math.sign

object ArrowSolver {

    data class FastAnalysis(
        val isSolved: Boolean,
        val initialFreeCount: Int,
        val maxDepth: Int,
        val clearedOrder: List<Int>,
        val stuckIndices: List<Int>,
        val initialFreeIndices: List<Int>
    )

    /**
     * Ultra-fast O(N * max(W, H)) grid-based Kahn topological solver for integer grid paths.
     * Each path is ordered from tail -> head (last cell is the arrowhead).
     */
    fun analyzeGrid(
        paths: List<List<Pair<Int, Int>>>,
        gridW: Int,
        gridH: Int
    ): FastAnalysis {
        val n = paths.size
        if (n == 0) {
            return FastAnalysis(true, 0, 0, emptyList(), emptyList(), emptyList())
        }

        val owner = IntArray(gridW * gridH) { -1 }
        val headX = IntArray(n)
        val headY = IntArray(n)
        val dirX = IntArray(n)
        val dirY = IntArray(n)
        val alive = BooleanArray(n) { true }

        for (i in 0 until n) {
            val p = paths[i]
            for (cell in p) {
                val idx = cell.second * gridW + cell.first
                if (idx in owner.indices) owner[idx] = i
            }
            if (p.size >= 2) {
                val head = p.last()
                val prev = p[p.size - 2]
                headX[i] = head.first
                headY[i] = head.second
                dirX[i] = (head.first - prev.first).sign
                dirY[i] = (head.second - prev.second).sign
            } else if (p.size == 1) {
                headX[i] = p[0].first
                headY[i] = p[0].second
                dirX[i] = 1
                dirY[i] = 0
            }
        }

        fun findFirstBlocker(arrowIdx: Int): Int {
            val dx = dirX[arrowIdx]
            val dy = dirY[arrowIdx]
            if (dx == 0 && dy == 0) return -1
            var x = headX[arrowIdx] + dx
            var y = headY[arrowIdx] + dy
            while (x in 0 until gridW && y in 0 until gridH) {
                val hit = owner[y * gridW + x]
                if (hit >= 0) return hit
                x += dx
                y += dy
            }
            return -1
        }

        val dependents = Array(n) { mutableListOf<Int>() }
        var currentWave = mutableListOf<Int>()

        for (i in 0 until n) {
            val blocker = findFirstBlocker(i)
            if (blocker == -1) {
                currentWave.add(i)
            } else {
                dependents[blocker].add(i)
            }
        }

        val initialFreeIndices = currentWave.toList()
        val initialFreeCount = currentWave.size
        val clearedOrder = ArrayList<Int>(n)
        var maxDepth = 0

        while (currentWave.isNotEmpty()) {
            maxDepth++
            val candidatesToRecheck = mutableListOf<Int>()

            // Remove entire wave from grid first (wave-by-wave Kahn peeling)
            for (idx in currentWave) {
                if (!alive[idx]) continue
                alive[idx] = false
                clearedOrder.add(idx)
                for (cell in paths[idx]) {
                    val flat = cell.second * gridW + cell.first
                    if (flat in owner.indices && owner[flat] == idx) {
                        owner[flat] = -1
                    }
                }
                candidatesToRecheck.addAll(dependents[idx])
                dependents[idx].clear()
            }

            val nextWave = mutableListOf<Int>()
            for (cand in candidatesToRecheck) {
                if (!alive[cand]) continue
                val newBlocker = findFirstBlocker(cand)
                if (newBlocker == -1) {
                    nextWave.add(cand)
                } else {
                    dependents[newBlocker].add(cand)
                }
            }
            currentWave = nextWave
        }

        val stuckIndices = (0 until n).filter { alive[it] }
        return FastAnalysis(
            isSolved = stuckIndices.isEmpty(),
            initialFreeCount = initialFreeCount,
            maxDepth = maxDepth,
            clearedOrder = clearedOrder,
            stuckIndices = stuckIndices,
            initialFreeIndices = initialFreeIndices
        )
    }

    /**
     * Returns a list of arrows that can exit immediately without colliding.
     */
    fun findSolvableArrows(
        arrows: List<Arrow>,
        boardWidth: Float,
        boardHeight: Float
    ): List<Arrow> {
        val activeArrows = arrows.filter {
            it.state != ArrowState.EXITED && it.state != ArrowState.MOVING
        }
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
        return solvable.firstOrNull { !it.isGlowing } ?: solvable.firstOrNull()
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
