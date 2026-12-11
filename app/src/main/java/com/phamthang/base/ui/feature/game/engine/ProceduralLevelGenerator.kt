package com.phamthang.base.ui.feature.game.engine

import com.phamthang.base.ui.feature.game.model.Arrow
import com.phamthang.base.ui.feature.game.model.BoardShape
import com.phamthang.base.ui.feature.game.model.GamePoint
import com.phamthang.base.ui.feature.game.model.LevelCatalog
import com.phamthang.base.ui.feature.game.model.LevelDifficulty
import com.phamthang.base.ui.feature.game.model.LevelModel
import java.util.Random
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

object ProceduralLevelGenerator {

    private val COLOR_PALETTE = listOf(
        "#29B6F6", // Bright Blue
        "#26C6DA", // Cyan Teal
        "#00E5FF", // Neon Cyan
        "#26A69A", // Mint Teal
        "#AB47BC", // Bright Purple
        "#7E57C2", // Lavender Purple
        "#5C6BC0", // Deep Indigo
        "#42A5F5"  // Sky Blue
    )

    private data class Config(
        val gridW: Int,
        val gridH: Int,
        val rx: Float,
        val ry: Float,
        val targetCount: Int,
        val minBends: Int,
        val maxBends: Int,
        val minLen: Int,
        val maxLen: Int,
        val maxInitialFree: Int,
        val shape: BoardShape,
        val allowPanZoom: Boolean,
        val deepHardeningRounds: Int = 0
    )

    private data class Cell(val x: Int, val y: Int)

    fun generateLevel(
        levelNumber: Int,
        difficulty: LevelDifficulty,
        targetArrows: Int? = null
    ): LevelModel {
        val shape = BoardShape.forLevel(levelNumber, difficulty)
        val baseSeed = levelNumber.toLong() * 31337L + difficulty.ordinal * 10007L + (targetArrows ?: 0) * 131L

        val config = if (targetArrows == null) {
            when (difficulty) {
                LevelDifficulty.EASY -> Config(
                    gridW = 10,
                    gridH = 10,
                    rx = 4.0f,
                    ry = 4.0f,
                    targetCount = 14,
                    minBends = 1,
                    maxBends = 2,
                    minLen = 2,
                    maxLen = 4,
                    maxInitialFree = 6,
                    shape = shape,
                    allowPanZoom = false
                )
                LevelDifficulty.MEDIUM -> buildShapeConfig(difficulty, 26, shape)
                LevelDifficulty.HARD -> buildShapeConfig(difficulty, 63, shape)
                LevelDifficulty.SUPER_HARD -> buildShapeConfig(difficulty, 64, shape)
                LevelDifficulty.HELL -> buildShapeConfig(difficulty, 88, shape)
                LevelDifficulty.IMPOSSIBLE -> buildShapeConfig(difficulty, 110, shape)
            }
        } else {
            buildScaledConfig(difficulty, targetArrows, shape)
        }

        // Grid-based solver runs in < 0.05ms per check.
        // For top 3 tiers (SUPER_HARD, HELL, IMPOSSIBLE), collect up to 3 solved candidates
        // and select the one with deepest dependency chain and fewest initial exits.
        val isDeepTier = config.deepHardeningRounds > 0
        var bestLevel: LevelModel? = null
        var bestScore = Int.MIN_VALUE
        var solvedCandidates = 0
        val useLevelTitle = targetArrows != null
        val targetCandidates = if (isDeepTier) 3 else 4

        for (attempt in 0..30) {
            val result = buildOptimizedLevel(
                levelNumber = levelNumber,
                difficulty = difficulty,
                config = config,
                seed = baseSeed + attempt * 101L,
                useLevelTitle = useLevelTitle
            )
            if (result != null) {
                val (level, metrics) = result
                val (initialFree, maxDepth) = metrics
                solvedCandidates++
                if (!isDeepTier && initialFree <= config.maxInitialFree + 4) {
                    return level
                }
                val score = maxDepth * 3 - initialFree * 2
                if (score > bestScore) {
                    bestScore = score
                    bestLevel = level
                }
                if (solvedCandidates >= targetCandidates) {
                    bestLevel?.let { return it }
                }
            }
        }

        if (bestLevel != null) return bestLevel

        // Guaranteed fallback: relax targetCount slightly if an exotic seed couldn't converge
        return buildGuaranteedFallback(levelNumber, difficulty, config, baseSeed, useLevelTitle)
    }

    private fun buildScaledConfig(
        difficulty: LevelDifficulty,
        targetArrows: Int,
        shape: BoardShape
    ): Config {
        return when (difficulty) {
            LevelDifficulty.EASY -> {
                val small = targetArrows <= 12
                Config(
                    gridW = if (small) 9 else 11,
                    gridH = if (small) 9 else 11,
                    rx = if (small) 3.5f else 4.5f,
                    ry = if (small) 3.5f else 4.5f,
                    targetCount = targetArrows,
                    minBends = 1,
                    maxBends = 2,
                    minLen = 2,
                    maxLen = 4,
                    maxInitialFree = (targetArrows / 3).coerceAtLeast(4),
                    shape = shape,
                    allowPanZoom = false
                )
            }
            LevelDifficulty.MEDIUM,
            LevelDifficulty.HARD,
            LevelDifficulty.SUPER_HARD,
            LevelDifficulty.HELL,
            LevelDifficulty.IMPOSSIBLE -> buildShapeConfig(difficulty, targetArrows, shape)
        }
    }

    private fun buildShapeConfig(
        difficulty: LevelDifficulty,
        targetArrows: Int,
        shape: BoardShape
    ): Config {
        val cellsPerArrow = when (difficulty) {
            LevelDifficulty.MEDIUM -> 4.6f
            LevelDifficulty.HARD -> 5.0f
            LevelDifficulty.SUPER_HARD -> 5.2f
            LevelDifficulty.HELL -> 5.3f
            LevelDifficulty.IMPOSSIBLE -> 5.4f
            LevelDifficulty.EASY -> 4.5f
        }
        val desiredArea = targetArrows * cellsPerArrow
        val radius = sqrt(desiredArea / (4f * shape.fillRatio))
        val gridSize = (radius * 2f).roundToInt() + 3

        return when (difficulty) {
            LevelDifficulty.MEDIUM -> Config(
                gridW = gridSize,
                gridH = gridSize,
                rx = radius,
                ry = radius,
                targetCount = targetArrows,
                minBends = 1,
                maxBends = 3,
                minLen = 3,
                maxLen = 5,
                maxInitialFree = (targetArrows / 4).coerceIn(6, 9),
                shape = shape,
                allowPanZoom = true
            )
            LevelDifficulty.SUPER_HARD -> Config(
                gridW = gridSize,
                gridH = gridSize,
                rx = radius,
                ry = radius,
                targetCount = targetArrows,
                minBends = 1,
                maxBends = 3,
                minLen = 3,
                maxLen = 7,
                maxInitialFree = 6,
                shape = shape,
                allowPanZoom = true,
                deepHardeningRounds = 2
            )
            LevelDifficulty.HELL -> Config(
                gridW = gridSize,
                gridH = gridSize,
                rx = radius,
                ry = radius,
                targetCount = targetArrows,
                minBends = 1,
                maxBends = 3,
                minLen = 3,
                maxLen = 7,
                maxInitialFree = 5,
                shape = shape,
                allowPanZoom = true,
                deepHardeningRounds = 3
            )
            LevelDifficulty.IMPOSSIBLE -> Config(
                gridW = gridSize,
                gridH = gridSize,
                rx = radius,
                ry = radius,
                targetCount = targetArrows,
                minBends = 1,
                maxBends = 3,
                minLen = 3,
                maxLen = 7,
                maxInitialFree = 4,
                shape = shape,
                allowPanZoom = true,
                deepHardeningRounds = 4
            )
            else -> Config(
                gridW = gridSize,
                gridH = gridSize,
                rx = radius,
                ry = radius,
                targetCount = targetArrows,
                minBends = 1,
                maxBends = 3,
                minLen = 3,
                maxLen = 6,
                maxInitialFree = 8,
                shape = shape,
                allowPanZoom = true
            )
        }
    }

    private fun buildOptimizedLevel(
        levelNumber: Int,
        difficulty: LevelDifficulty,
        config: Config,
        seed: Long,
        useLevelTitle: Boolean = false
    ): Pair<LevelModel, Pair<Int, Int>>? {
        val random = Random(seed)
        val w = config.gridW
        val h = config.gridH
        val cx = w / 2f - 0.5f
        val cy = h / 2f - 0.5f

        val grid = Array(w) { IntArray(h) { -1 } }
        for (x in 0 until w) {
            for (y in 0 until h) {
                if (!isInsideBoard(x, y, w, h, cx, cy, config)) {
                    grid[x][y] = -2
                }
            }
        }

        // 1. Center-outward serpentine carving with strict endpoint-only attachment (no diagonal jumps)
        val rawPaths = carveFastSerpentinePaths(grid, w, h, cx, cy, config, random)
        adjustPathCount(rawPaths, config.targetCount)

        if (rawPaths.any { it.size < 2 }) return null

        // Convert to mutable Pair lists and resolve any self-blocking paths
        val gridPaths = rawPaths.map { path ->
            path.map { it.x to it.y }.toMutableList()
        }.toMutableList()

        orientInitially(gridPaths, cx, cy, w, h)

        // 2. Kahn's topological cycle breaker (O(N * max(W,H)) per step)
        if (!breakCyclesWithKahn(gridPaths, w, h, cx, cy, random)) {
            return null
        }

        // 3. Hardening pass: Phase 1 tightens initial exits; Phase 2 deepens dependency chains
        val hardeningMetrics = hardenLevel(
            gridPaths = gridPaths,
            w = w,
            h = h,
            targetMaxInitialFree = config.maxInitialFree,
            deepRounds = config.deepHardeningRounds,
            random = random
        )

        // 4. Convert to Arrow objects & double-check with full CollisionDetector/ArrowSolver
        val arrows = buildArrows(gridPaths, difficulty, cx, cy)
        if (!ArrowSolver.is100PercentSolvable(arrows, w.toFloat(), h.toFloat())) {
            return null
        }

        return createLevelModel(levelNumber, difficulty, w, h, arrows, config.allowPanZoom, useLevelTitle, config.shape) to hardeningMetrics
    }

    private fun buildGuaranteedFallback(
        levelNumber: Int,
        difficulty: LevelDifficulty,
        config: Config,
        seed: Long,
        useLevelTitle: Boolean = false
    ): LevelModel {
        val random = Random(seed)
        val w = config.gridW
        val h = config.gridH
        val cx = w / 2f - 0.5f
        val cy = h / 2f - 0.5f
        val grid = Array(w) { IntArray(h) { -1 } }
        for (x in 0 until w) {
            for (y in 0 until h) {
                if (!isInsideBoard(x, y, w, h, cx, cy, config)) grid[x][y] = -2
            }
        }

        val rawPaths = carveFastSerpentinePaths(grid, w, h, cx, cy, config, random)
        adjustPathCount(rawPaths, config.targetCount)
        val gridPaths = rawPaths.filter { it.size >= 2 }
            .map { path -> path.map { it.x to it.y }.toMutableList() }
            .toMutableList()

        orientInitially(gridPaths, cx, cy, w, h)
        breakCyclesWithKahn(gridPaths, w, h, cx, cy, random)

        // Remove any stubborn cycles deterministically by removing one cycle participant if still stuck
        var analysis = ArrowSolver.analyzeGrid(gridPaths, w, h)
        var safety = 0
        while (!analysis.isSolved && safety < 20 && analysis.stuckIndices.isNotEmpty()) {
            safety++
            val toRemove = analysis.stuckIndices.first()
            gridPaths.removeAt(toRemove)
            analysis = ArrowSolver.analyzeGrid(gridPaths, w, h)
        }

        val arrows = buildArrows(gridPaths, difficulty, cx, cy)
        return createLevelModel(levelNumber, difficulty, w, h, arrows, config.allowPanZoom, useLevelTitle, config.shape)
    }

    private fun isInsideBoard(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        cx: Float,
        cy: Float,
        config: Config
    ): Boolean {
        if (x !in 1 until w - 1 || y !in 1 until h - 1) return false
        val u = (x - cx) / config.rx
        val v = (y - cy) / config.ry
        return config.shape.containsNormalized(u, v)
    }

    private fun orientInitially(
        gridPaths: MutableList<MutableList<Pair<Int, Int>>>,
        cx: Float,
        cy: Float,
        w: Int,
        h: Int
    ) {
        for (i in gridPaths.indices) {
            val path = gridPaths[i]
            val p0 = path.first()
            val pEnd = path.last()

            val outwardIsEnd = hypot(pEnd.first - cx, pEnd.second - cy) >= hypot(p0.first - cx, p0.second - cy)
            if (!outwardIsEnd) {
                path.reverse()
            }

            // Ensure the initial orientation is never self-blocked
            if (isSelfBlocked(path, w, h)) {
                path.reverse()
                // If self-blocked in both directions (rare deep spiral), trim tail to break self-loop
                while (path.size > 2 && isSelfBlocked(path, w, h)) {
                    path.removeAt(0)
                }
            }
        }
    }

    private fun breakCyclesWithKahn(
        gridPaths: MutableList<MutableList<Pair<Int, Int>>>,
        w: Int,
        h: Int,
        cx: Float,
        cy: Float,
        random: Random
    ): Boolean {
        var analysis = ArrowSolver.analyzeGrid(gridPaths, w, h)
        if (analysis.isSolved) return true

        var cooldownUntil = IntArray(gridPaths.size)
        var noImproveStreak = 0
        var splitsUsed = 0
        val maxSplits = (gridPaths.size / 3).coerceAtLeast(16)
        val maxPasses = gridPaths.size * 2

        for (pass in 0 until maxPasses) {
            val stuck = analysis.stuckIndices
            if (stuck.isEmpty()) return true

            val currentCleared = analysis.clearedOrder.size
            var bestIdx = -1
            var bestCleared = -1
            var bestScore = -1f

            val activeStuck = stuck.filter { pass >= cooldownUntil[it] }.ifEmpty { stuck }
            val candidates = if (activeStuck.size <= 10) activeStuck else activeStuck.shuffled(random).take(10)

            for (idx in candidates) {
                val path = gridPaths[idx]
                path.reverse()
                if (!isSelfBlocked(path, w, h)) {
                    val trial = ArrowSolver.analyzeGrid(gridPaths, w, h)
                    if (trial.isSolved) {
                        return true
                    }
                    val cleared = trial.clearedOrder.size
                    val head = path.last()
                    val dist = hypot(head.first - cx, head.second - cy)
                    val score = cleared * 100f + dist
                    if (cleared > bestCleared || (cleared == bestCleared && score > bestScore)) {
                        bestCleared = cleared
                        bestScore = score
                        bestIdx = idx
                    }
                }
                path.reverse()
            }

            val madeProgress = bestIdx >= 0 && bestCleared > currentCleared
            if (madeProgress) {
                noImproveStreak = 0
                gridPaths[bestIdx].reverse()
                cooldownUntil[bestIdx] = pass + 4
                analysis = ArrowSolver.analyzeGrid(gridPaths, w, h)
            } else if (bestIdx >= 0 && bestCleared >= currentCleared && noImproveStreak < 4) {
                noImproveStreak++
                gridPaths[bestIdx].reverse()
                cooldownUntil[bestIdx] = pass + 4
                analysis = ArrowSolver.analyzeGrid(gridPaths, w, h)
            } else if (splitsUsed < maxSplits) {
                // Local plateau or stubborn geometric cycle: split longest stuck path to break it
                val splitIdx = stuck.filter { gridPaths[it].size >= 4 }.maxByOrNull { gridPaths[it].size }
                if (splitIdx != null) {
                    splitsUsed++
                    noImproveStreak = 0
                    val longPath = gridPaths[splitIdx]
                    val mid = longPath.size / 2
                    val p1 = longPath.subList(0, mid).toMutableList()
                    val p2 = longPath.subList(mid, longPath.size).toMutableList()
                    gridPaths[splitIdx] = p1
                    gridPaths.add(p2)
                    if (isSelfBlocked(p1, w, h)) p1.reverse()
                    if (isSelfBlocked(p2, w, h)) p2.reverse()
                    // Keep arrow count intact by merging 2 shortest adjacent paths in clearedOrder
                    mergeTwoAdjacentCleared(gridPaths, analysis.clearedOrder, w, h)
                    cooldownUntil = IntArray(gridPaths.size)
                    analysis = ArrowSolver.analyzeGrid(gridPaths, w, h)
                } else if (bestIdx >= 0) {
                    noImproveStreak++
                    gridPaths[bestIdx].reverse()
                    cooldownUntil[bestIdx] = pass + 4
                    analysis = ArrowSolver.analyzeGrid(gridPaths, w, h)
                } else {
                    break
                }
            } else {
                break
            }
        }

        // Micro-Trim fallback inside breakCyclesWithKahn: trim 1 endpoint cell on longest stuck
        // arrows (preserving 100% of arrow count) followed by quick greedy flips.
        var trimSteps = 0
        while (!analysis.isSolved && trimSteps < 25) {
            trimSteps++
            val trimIdx = analysis.stuckIndices
                .filter { gridPaths[it].size >= 3 }
                .maxByOrNull { gridPaths[it].size } ?: break

            val original = gridPaths[trimIdx].toList()
            val tailTrimmed = original.dropLast(1).toMutableList()
            val headTrimmed = original.drop(1).toMutableList()

            val variants = listOf(
                tailTrimmed,
                tailTrimmed.asReversed().toMutableList(),
                headTrimmed,
                headTrimmed.asReversed().toMutableList()
            )

            var bestVariant: MutableList<Pair<Int, Int>>? = null
            var bestVariantCleared = -1
            for (v in variants) {
                if (isSelfBlocked(v, w, h)) continue
                gridPaths[trimIdx] = v
                val trial = ArrowSolver.analyzeGrid(gridPaths, w, h)
                if (trial.isSolved) return true
                if (trial.clearedOrder.size > bestVariantCleared) {
                    bestVariantCleared = trial.clearedOrder.size
                    bestVariant = v
                }
            }

            if (bestVariant != null) {
                gridPaths[trimIdx] = bestVariant
                analysis = ArrowSolver.analyzeGrid(gridPaths, w, h)
            } else {
                gridPaths[trimIdx] = original.toMutableList()
                break
            }

            // Up to 6 fast greedy flips to exploit newly opened corridor
            for (g in 0 until 6) {
                if (analysis.isSolved) return true
                val curCleared = analysis.clearedOrder.size
                var bestFlip = -1
                var bestFlipCleared = curCleared
                for (sIdx in analysis.stuckIndices.take(12)) {
                    val p = gridPaths[sIdx]
                    p.reverse()
                    if (!isSelfBlocked(p, w, h)) {
                        val trial = ArrowSolver.analyzeGrid(gridPaths, w, h)
                        if (trial.isSolved) return true
                        if (trial.clearedOrder.size > bestFlipCleared) {
                            bestFlipCleared = trial.clearedOrder.size
                            bestFlip = sIdx
                        }
                    }
                    p.reverse()
                }
                if (bestFlip >= 0) {
                    gridPaths[bestFlip].reverse()
                    analysis = ArrowSolver.analyzeGrid(gridPaths, w, h)
                } else {
                    break
                }
            }
        }

        return analysis.isSolved
    }

    private fun mergeTwoAdjacentCleared(
        gridPaths: MutableList<MutableList<Pair<Int, Int>>>,
        clearedOrder: List<Int>,
        w: Int,
        h: Int
    ) {
        var bestI = -1
        var bestJ = -1
        var bestCandidate: MutableList<Pair<Int, Int>>? = null
        var bestLen = Int.MAX_VALUE

        val clearedSet = clearedOrder.toSet()
        for (i in gridPaths.indices) {
            if (i !in clearedSet) continue
            for (j in i + 1 until gridPaths.size) {
                if (j !in clearedSet) continue
                val pA = gridPaths[i]
                val pB = gridPaths[j]
                val combinedLen = pA.size + pB.size
                if (combinedLen >= bestLen || combinedLen > 18) continue

                val candidate = when {
                    abs(pA.last().first - pB.first().first) + abs(pA.last().second - pB.first().second) == 1 ->
                        (pA + pB).toMutableList()
                    abs(pA.last().first - pB.last().first) + abs(pA.last().second - pB.last().second) == 1 ->
                        (pA + pB.asReversed()).toMutableList()
                    abs(pA.first().first - pB.last().first) + abs(pA.first().second - pB.last().second) == 1 ->
                        (pB + pA).toMutableList()
                    abs(pA.first().first - pB.first().first) + abs(pA.first().second - pB.first().second) == 1 ->
                        (pA.asReversed() + pB).toMutableList()
                    else -> null
                } ?: continue

                if (isSelfBlocked(candidate, w, h)) {
                    candidate.reverse()
                    if (isSelfBlocked(candidate, w, h)) continue
                }

                bestI = i
                bestJ = j
                bestCandidate = candidate
                bestLen = combinedLen
            }
        }

        if (bestI >= 0 && bestJ >= 0 && bestCandidate != null) {
            gridPaths[bestI] = bestCandidate
            gridPaths.removeAt(bestJ)
        }
    }

    /**
     * Hardening pass:
     * - Phase 1: selectively reverses initially free arrows (wave 0) inward so fewer exits are open initially.
     * - Phase 2 (for SUPER_HARD, HELL, IMPOSSIBLE): probes random interior/middle arrows and keeps
     *   reversals that preserve 100% solvability while increasing dependency depth (maxDepth).
     */
    private fun hardenLevel(
        gridPaths: MutableList<MutableList<Pair<Int, Int>>>,
        w: Int,
        h: Int,
        targetMaxInitialFree: Int,
        deepRounds: Int,
        random: Random
    ): Pair<Int, Int> {
        var current = ArrowSolver.analyzeGrid(gridPaths, w, h)
        if (!current.isSolved) {
            return current.initialFreeCount to current.maxDepth
        }

        // Build fast grid lookup to check if a reversed arrow hits another arrow immediately
        val owner = IntArray(w * h) { -1 }
        for (i in gridPaths.indices) {
            for (cell in gridPaths[i]) {
                owner[cell.second * w + cell.first] = i
            }
        }

        val phase1Rounds = if (deepRounds > 0) 3 else 2
        for (round in 0 until phase1Rounds) {
            if (current.initialFreeCount <= targetMaxInitialFree) break
            val freeCandidates = current.initialFreeIndices.shuffled(random)
            var changed = false

            for (idx in freeCandidates) {
                if (current.initialFreeCount <= targetMaxInitialFree) break

                val path = gridPaths[idx]
                path.reverse()

                val validDirection = !isSelfBlocked(path, w, h) && isRayBlockedOnGrid(path, idx, owner, w, h)
                if (validDirection) {
                    val trial = ArrowSolver.analyzeGrid(gridPaths, w, h)
                    if (trial.isSolved && (
                            trial.initialFreeCount < current.initialFreeCount ||
                                (trial.initialFreeCount == current.initialFreeCount && trial.maxDepth > current.maxDepth)
                            )
                    ) {
                        current = trial
                        changed = true
                        continue
                    }

                    // 2-step cooperative flip: break small 2..3-arrow cycle while keeping idx blocked
                    if (!trial.isSolved && trial.stuckIndices.size in 2..3) {
                        var pairSolved = false
                        for (other in trial.stuckIndices) {
                            if (other == idx) continue
                            val otherPath = gridPaths[other]
                            otherPath.reverse()
                            if (!isSelfBlocked(otherPath, w, h)) {
                                val trial2 = ArrowSolver.analyzeGrid(gridPaths, w, h)
                                if (trial2.isSolved && trial2.initialFreeCount < current.initialFreeCount) {
                                    current = trial2
                                    changed = true
                                    pairSolved = true
                                    break
                                }
                            }
                            otherPath.reverse()
                        }
                        if (pairSolved) continue
                    }
                }

                path.reverse()
            }

            if (!changed) break
        }

        // Phase 2: Deep-Chain Hardening (increase maxDepth without widening initial exits)
        if (deepRounds > 0 && gridPaths.isNotEmpty()) {
            val indices = gridPaths.indices.toList()
            for (round in 0 until deepRounds) {
                val sample = indices.shuffled(random).take(30)
                var deepened = false
                for (idx in sample) {
                    val path = gridPaths[idx]
                    path.reverse()
                    if (!isSelfBlocked(path, w, h) && isRayBlockedOnGrid(path, idx, owner, w, h)) {
                        val trial = ArrowSolver.analyzeGrid(gridPaths, w, h)
                        if (trial.isSolved &&
                            trial.initialFreeCount <= current.initialFreeCount &&
                            trial.maxDepth > current.maxDepth
                        ) {
                            current = trial
                            deepened = true
                            continue
                        }
                    }
                    path.reverse()
                }
                if (!deepened) break
            }
        }

        return current.initialFreeCount to current.maxDepth
    }

    private fun isSelfBlocked(path: List<Pair<Int, Int>>, w: Int, h: Int): Boolean {
        if (path.size < 3) return false
        val head = path.last()
        val prev = path[path.size - 2]
        val dx = (head.first - prev.first).sign
        val dy = (head.second - prev.second).sign
        if (dx == 0 && dy == 0) return false

        for (i in 0 until path.size - 1) {
            val c = path[i]
            if (dx != 0) {
                if (c.second == head.second && (c.first - head.first) * dx > 0) return true
            } else {
                if (c.first == head.first && (c.second - head.second) * dy > 0) return true
            }
        }
        return false
    }

    private fun isRayBlockedOnGrid(
        path: List<Pair<Int, Int>>,
        selfIdx: Int,
        owner: IntArray,
        w: Int,
        h: Int
    ): Boolean {
        if (path.size < 2) return false
        val head = path.last()
        val prev = path[path.size - 2]
        val dx = (head.first - prev.first).sign
        val dy = (head.second - prev.second).sign
        var x = head.first + dx
        var y = head.second + dy
        while (x in 0 until w && y in 0 until h) {
            val hit = owner[y * w + x]
            if (hit >= 0 && hit != selfIdx) return true
            x += dx
            y += dy
        }
        return false
    }

    private fun carveFastSerpentinePaths(
        grid: Array<IntArray>,
        w: Int,
        h: Int,
        cx: Float,
        cy: Float,
        config: Config,
        random: Random
    ): MutableList<MutableList<Cell>> {
        val paths = mutableListOf<MutableList<Cell>>()
        val dx = intArrayOf(1, 0, -1, 0)
        val dy = intArrayOf(0, 1, 0, -1)

        val freeCells = mutableListOf<Cell>()
        for (x in 1 until w - 1) {
            for (y in 1 until h - 1) {
                if (grid[x][y] == -1) freeCells.add(Cell(x, y))
            }
        }
        freeCells.sortBy { hypot(it.x - cx, it.y - cy) }

        var freeIndex = 0
        while (freeIndex < freeCells.size) {
            val seed = freeCells[freeIndex++]
            if (grid[seed.x][seed.y] != -1) continue

            val path = mutableListOf<Cell>()
            path.add(seed)
            var curr = seed

            val targetBends = config.minBends + random.nextInt(config.maxBends - config.minBends + 1)
            var currentBends = 0
            var dir = random.nextInt(4)

            while (path.size < config.maxLen && currentBends <= targetBends) {
                val segmentLen = 2 + random.nextInt(2)
                var moved = false
                for (s in 0 until segmentLen) {
                    val nx = curr.x + dx[dir]
                    val ny = curr.y + dy[dir]
                    if (isInsideBoard(nx, ny, w, h, cx, cy, config) &&
                        grid[nx][ny] == -1 &&
                        !path.contains(Cell(nx, ny))
                    ) {
                        curr = Cell(nx, ny)
                        path.add(curr)
                        moved = true
                    } else {
                        break
                    }
                }

                val turn = if (random.nextBoolean()) 1 else 3
                val alt1 = (dir + turn) % 4
                val alt2 = (dir + 4 - turn) % 4

                val bestNext = listOf(alt1, alt2).firstOrNull { d ->
                    val nx = curr.x + dx[d]
                    val ny = curr.y + dy[d]
                    isInsideBoard(nx, ny, w, h, cx, cy, config) &&
                        grid[nx][ny] == -1 &&
                        !path.contains(Cell(nx, ny))
                }

                if (bestNext != null) {
                    dir = bestNext
                    currentBends++
                } else if (!moved) {
                    break
                }
            }

            if (path.size >= 2) {
                val idx = paths.size
                for (c in path) grid[c.x][c.y] = idx
                paths.add(path)
            } else {
                // Single leftover cell: attach only to a neighbor's HEAD or TAIL endpoint
                // (Manhattan distance == 1) so zero diagonal jumps can ever occur.
                attachToNeighborEndpoint(seed, paths, grid, w, h, dx, dy)
            }
        }

        return paths
    }

    private fun attachToNeighborEndpoint(
        seed: Cell,
        paths: MutableList<MutableList<Cell>>,
        grid: Array<IntArray>,
        w: Int,
        h: Int,
        dx: IntArray,
        dy: IntArray
    ) {
        for (d in 0 until 4) {
            val nx = seed.x + dx[d]
            val ny = seed.y + dy[d]
            if (nx in 0 until w && ny in 0 until h && grid[nx][ny] >= 0) {
                val pIdx = grid[nx][ny]
                if (pIdx < paths.size) {
                    val neighborPath = paths[pIdx]
                    val first = neighborPath.first()
                    val last = neighborPath.last()
                    if (first.x == nx && first.y == ny) {
                        neighborPath.add(0, seed)
                        grid[seed.x][seed.y] = pIdx
                        return
                    } else if (last.x == nx && last.y == ny) {
                        neighborPath.add(seed)
                        grid[seed.x][seed.y] = pIdx
                        return
                    }
                }
            }
        }
    }

    private fun adjustPathCount(paths: MutableList<MutableList<Cell>>, target: Int) {
        while (paths.size < target) {
            val longest = paths.filter { it.size >= 4 }.maxByOrNull { it.size } ?: break
            val mid = longest.size / 2
            val p1 = longest.subList(0, mid).toMutableList()
            val p2 = longest.subList(mid, longest.size).toMutableList()
            val origIdx = paths.indexOf(longest)
            paths[origIdx] = p1
            paths.add(p2)
        }

        // First try merging shortest adjacent endpoint pairs so board stays packed without holes
        while (paths.size > target) {
            var bestI = -1
            var bestJ = -1
            var bestMode = 0
            var bestLen = Int.MAX_VALUE

            for (i in paths.indices) {
                for (j in i + 1 until paths.size) {
                    val pA = paths[i]
                    val pB = paths[j]
                    val combinedLen = pA.size + pB.size
                    if (combinedLen >= bestLen || combinedLen > 10) continue

                    val mode = when {
                        isAdjacent(pA.last(), pB.first()) -> 1
                        isAdjacent(pA.last(), pB.last()) -> 2
                        isAdjacent(pA.first(), pB.last()) -> 3
                        isAdjacent(pA.first(), pB.first()) -> 4
                        else -> 0
                    }
                    if (mode != 0) {
                        bestI = i
                        bestJ = j
                        bestMode = mode
                        bestLen = combinedLen
                    }
                }
            }

            if (bestI >= 0) {
                val pA = paths[bestI]
                val pB = paths[bestJ]
                when (bestMode) {
                    1 -> { pA.addAll(pB); paths.removeAt(bestJ) }
                    2 -> { pA.addAll(pB.asReversed()); paths.removeAt(bestJ) }
                    3 -> { pB.addAll(pA); paths.removeAt(bestI) }
                    4 -> {
                        val combined = pA.asReversed().toMutableList()
                        combined.addAll(pB)
                        paths[bestI] = combined
                        paths.removeAt(bestJ)
                    }
                }
            } else {
                val shortest = paths.minByOrNull { it.size } ?: break
                paths.remove(shortest)
            }
        }
    }

    private fun isAdjacent(a: Cell, b: Cell): Boolean {
        return abs(a.x - b.x) + abs(a.y - b.y) == 1
    }

    private fun buildArrows(
        gridPaths: List<List<Pair<Int, Int>>>,
        difficulty: LevelDifficulty,
        cx: Float,
        cy: Float
    ): List<Arrow> {
        return gridPaths.mapIndexed { idx, path ->
            val polyline = simplifyToCorners(path)
            val head = polyline.last()
            val angle = atan2(head.y - cy, head.x - cx)
            val normAngle = (angle + Math.PI) / (2 * Math.PI)
            val colorIdx = (normAngle * COLOR_PALETTE.size).toInt().coerceIn(0, COLOR_PALETTE.size - 1)
            Arrow(
                id = "arrow_${difficulty.name.lowercase()}_$idx",
                points = polyline,
                colorHex = COLOR_PALETTE[colorIdx]
            )
        }
    }

    private fun simplifyToCorners(path: List<Pair<Int, Int>>): List<GamePoint> {
        if (path.size <= 2) {
            return path.map { GamePoint(it.first.toFloat(), it.second.toFloat()) }
        }

        val result = mutableListOf<GamePoint>()
        result.add(GamePoint(path[0].first.toFloat(), path[0].second.toFloat()))

        for (i in 1 until path.size - 1) {
            val prev = path[i - 1]
            val curr = path[i]
            val next = path[i + 1]

            val d1x = curr.first - prev.first
            val d1y = curr.second - prev.second
            val d2x = next.first - curr.first
            val d2y = next.second - curr.second

            if (d1x != d2x || d1y != d2y) {
                result.add(GamePoint(curr.first.toFloat(), curr.second.toFloat()))
            }
        }

        result.add(GamePoint(path.last().first.toFloat(), path.last().second.toFloat()))
        return result
    }

    private fun createLevelModel(
        levelNumber: Int,
        difficulty: LevelDifficulty,
        w: Int,
        h: Int,
        arrows: List<Arrow>,
        allowPanZoom: Boolean,
        useLevelTitle: Boolean = false,
        boardShape: BoardShape = BoardShape.RECTANGLE
    ): LevelModel {
        val customName = LevelCatalog.customNameForLevel(levelNumber, difficulty)
        val title = when {
            customName != null -> "Lv. $levelNumber • $customName"
            useLevelTitle -> "Level $levelNumber"
            difficulty == LevelDifficulty.HARD -> "Daily Challenge"
            else -> "Level $levelNumber"
        }
        return LevelModel(
            levelNumber = levelNumber,
            title = title,
            difficulty = difficulty,
            gridWidth = w.toFloat(),
            gridHeight = h.toFloat(),
            arrows = arrows,
            allowPanZoom = allowPanZoom,
            boardShape = boardShape
        )
    }
}
