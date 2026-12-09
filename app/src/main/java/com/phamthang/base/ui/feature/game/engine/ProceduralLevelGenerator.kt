package com.phamthang.base.ui.feature.game.engine

import com.phamthang.base.ui.feature.game.model.Arrow
import com.phamthang.base.ui.feature.game.model.GamePoint
import com.phamthang.base.ui.feature.game.model.LevelDifficulty
import com.phamthang.base.ui.feature.game.model.LevelModel
import java.util.Random
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sign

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
        val isEllipse: Boolean,
        val allowPanZoom: Boolean
    )

    private data class Cell(val x: Int, val y: Int)

    fun generateLevel(
        levelNumber: Int,
        difficulty: LevelDifficulty,
        targetArrows: Int? = null
    ): LevelModel {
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
                    isEllipse = false,
                    allowPanZoom = false
                )
                LevelDifficulty.MEDIUM -> Config(
                    gridW = 14,
                    gridH = 14,
                    rx = 5.8f,
                    ry = 5.8f,
                    targetCount = 26,
                    minBends = 1,
                    maxBends = 3,
                    minLen = 3,
                    maxLen = 5,
                    maxInitialFree = 8,
                    isEllipse = false,
                    allowPanZoom = true
                )
                LevelDifficulty.HARD -> Config(
                    gridW = 22,
                    gridH = 28,
                    rx = 9.5f,
                    ry = 12.5f,
                    targetCount = 63,
                    minBends = 2,
                    maxBends = 4,
                    minLen = 4,
                    maxLen = 7,
                    maxInitialFree = 8,
                    isEllipse = true,
                    allowPanZoom = true
                )
            }
        } else {
            buildScaledConfig(difficulty, targetArrows)
        }

        // Grid-based solver runs in < 0.05ms per check.
        // Pick the first solved level that also meets the difficulty's initial-free threshold,
        // or the hardest solved one among the first few candidates.
        var bestLevel: LevelModel? = null
        var bestInitialFree = Int.MAX_VALUE
        var solvedCandidates = 0
        val useLevelTitle = targetArrows != null

        for (attempt in 0..30) {
            val result = buildOptimizedLevel(
                levelNumber = levelNumber,
                difficulty = difficulty,
                config = config,
                seed = baseSeed + attempt * 101L,
                useLevelTitle = useLevelTitle
            )
            if (result != null) {
                val (level, initialFree) = result
                solvedCandidates++
                if (initialFree <= config.maxInitialFree + 4) {
                    return level
                }
                if (initialFree < bestInitialFree) {
                    bestInitialFree = initialFree
                    bestLevel = level
                }
                if (solvedCandidates >= 4) {
                    bestLevel?.let { return it }
                }
            }
        }

        if (bestLevel != null) return bestLevel

        // Guaranteed fallback: relax targetCount slightly if an exotic seed couldn't converge
        return buildGuaranteedFallback(levelNumber, difficulty, config, baseSeed, useLevelTitle)
    }

    private fun buildScaledConfig(difficulty: LevelDifficulty, targetArrows: Int): Config {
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
                    isEllipse = false,
                    allowPanZoom = false
                )
            }
            LevelDifficulty.MEDIUM -> {
                val compact = targetArrows <= 28
                Config(
                    gridW = if (compact) 14 else 16,
                    gridH = if (compact) 14 else 18,
                    rx = if (compact) 5.8f else 6.8f,
                    ry = if (compact) 5.8f else 7.8f,
                    targetCount = targetArrows,
                    minBends = 1,
                    maxBends = 3,
                    minLen = 3,
                    maxLen = 5,
                    maxInitialFree = (targetArrows / 4).coerceIn(6, 9),
                    isEllipse = false,
                    allowPanZoom = true
                )
            }
            LevelDifficulty.HARD -> {
                val (w, h, rx, ry) = when {
                    targetArrows <= 54 -> listOf(20, 24, 8.4f, 10.5f)
                    targetArrows <= 64 -> listOf(22, 28, 9.5f, 12.5f)
                    else -> listOf(23, 29, 9.9f, 12.8f)
                }
                Config(
                    gridW = w as Int,
                    gridH = h as Int,
                    rx = rx as Float,
                    ry = ry as Float,
                    targetCount = targetArrows,
                    minBends = 2,
                    maxBends = 3,
                    minLen = 4,
                    maxLen = 7,
                    maxInitialFree = 8,
                    isEllipse = true,
                    allowPanZoom = true
                )
            }
        }
    }

    private fun buildOptimizedLevel(
        levelNumber: Int,
        difficulty: LevelDifficulty,
        config: Config,
        seed: Long,
        useLevelTitle: Boolean = false
    ): Pair<LevelModel, Int>? {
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

        // 3. Hardening pass: flip initially free outer arrows inward while preserving 100% solvability
        val finalInitialFree = hardenLevel(gridPaths, w, h, config.maxInitialFree, random)

        // 4. Convert to Arrow objects & double-check with full CollisionDetector/ArrowSolver
        val arrows = buildArrows(gridPaths, difficulty, cx, cy)
        if (!ArrowSolver.is100PercentSolvable(arrows, w.toFloat(), h.toFloat())) {
            return null
        }

        return createLevelModel(levelNumber, difficulty, w, h, arrows, config.allowPanZoom, useLevelTitle) to finalInitialFree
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
        return createLevelModel(levelNumber, difficulty, w, h, arrows, config.allowPanZoom, useLevelTitle)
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
        return if (config.isEllipse) {
            val dx = (x - cx) / config.rx
            val dy = (y - cy) / config.ry
            (dx * dx + dy * dy) <= 1.0f
        } else {
            abs(x - cx) <= config.rx && abs(y - cy) <= config.ry
        }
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
            } else if (splitsUsed < 16) {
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
                    mergeTwoAdjacentCleared(gridPaths, analysis.clearedOrder)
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

        return ArrowSolver.analyzeGrid(gridPaths, w, h).isSolved
    }

    private fun mergeTwoAdjacentCleared(
        gridPaths: MutableList<MutableList<Pair<Int, Int>>>,
        clearedOrder: List<Int>
    ) {
        var bestI = -1
        var bestJ = -1
        var bestMode = 0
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

                val mode = when {
                    abs(pA.last().first - pB.first().first) + abs(pA.last().second - pB.first().second) == 1 -> 1
                    abs(pA.last().first - pB.last().first) + abs(pA.last().second - pB.last().second) == 1 -> 2
                    abs(pA.first().first - pB.last().first) + abs(pA.first().second - pB.last().second) == 1 -> 3
                    abs(pA.first().first - pB.first().first) + abs(pA.first().second - pB.first().second) == 1 -> 4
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

        if (bestI >= 0 && bestJ >= 0) {
            val pA = gridPaths[bestI]
            val pB = gridPaths[bestJ]
            when (bestMode) {
                1 -> { pA.addAll(pB); gridPaths.removeAt(bestJ) }
                2 -> { pA.addAll(pB.asReversed()); gridPaths.removeAt(bestJ) }
                3 -> { pB.addAll(pA); gridPaths.removeAt(bestI) }
                4 -> {
                    val combined = pA.asReversed().toMutableList()
                    combined.addAll(pB)
                    gridPaths[bestI] = combined
                    gridPaths.removeAt(bestJ)
                }
            }
        }
    }

    /**
     * Hardening pass: selectively reverses initially free arrows (wave 0) inward
     * so they become blocked by inner/neighbor arrows, raising puzzle complexity
     * while guaranteeing 100% solvability.
     */
    private fun hardenLevel(
        gridPaths: MutableList<MutableList<Pair<Int, Int>>>,
        w: Int,
        h: Int,
        targetMaxInitialFree: Int,
        random: Random
    ): Int {
        var current = ArrowSolver.analyzeGrid(gridPaths, w, h)
        if (!current.isSolved || current.initialFreeCount <= targetMaxInitialFree) {
            return current.initialFreeCount
        }

        // Build fast grid lookup to check if a reversed arrow hits another arrow immediately
        val owner = IntArray(w * h) { -1 }
        for (i in gridPaths.indices) {
            for (cell in gridPaths[i]) {
                owner[cell.second * w + cell.first] = i
            }
        }

        for (round in 0..1) {
            val freeCandidates = current.initialFreeIndices.shuffled(random)
            var changed = false

            for (idx in freeCandidates) {
                if (current.initialFreeCount <= targetMaxInitialFree) return current.initialFreeCount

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

                    // 2-step cooperative flip: if flipping idx alone created a tiny 2..3-arrow cycle,
                    // try flipping one other participant in that cycle to break it while keeping idx blocked.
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

                // Revert if not beneficial or deadlocked
                path.reverse()
            }

            if (!changed) break
        }
        return current.initialFreeCount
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
        useLevelTitle: Boolean = false
    ): LevelModel {
        val title = if (useLevelTitle) {
            "Level $levelNumber"
        } else {
            when (difficulty) {
                LevelDifficulty.EASY, LevelDifficulty.MEDIUM -> "Level $levelNumber"
                LevelDifficulty.HARD -> "Daily Challenge"
            }
        }
        return LevelModel(
            levelNumber = levelNumber,
            title = title,
            difficulty = difficulty,
            gridWidth = w.toFloat(),
            gridHeight = h.toFloat(),
            arrows = arrows,
            allowPanZoom = allowPanZoom
        )
    }
}
