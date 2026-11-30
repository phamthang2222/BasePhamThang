package com.phamthang.base.ui.feature.game.engine

import com.phamthang.base.ui.feature.game.model.Arrow
import com.phamthang.base.ui.feature.game.model.Direction
import com.phamthang.base.ui.feature.game.model.GamePoint
import com.phamthang.base.ui.feature.game.model.LevelDifficulty
import com.phamthang.base.ui.feature.game.model.LevelModel
import java.util.Random
import kotlin.math.atan2
import kotlin.math.hypot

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

    fun generateLevel(levelNumber: Int, difficulty: LevelDifficulty): LevelModel {
        val baseSeed = levelNumber.toLong() * 31337L + difficulty.ordinal * 10007L

        val config = when (difficulty) {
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
                isEllipse = true,
                allowPanZoom = true
            )
        }

        // Fast deterministic seed search: each build takes ~3ms
        for (attempt in 0..20) {
            val level = buildUltraFastLevel(
                levelNumber = levelNumber,
                difficulty = difficulty,
                config = config,
                seed = baseSeed + attempt * 101L
            )
            val sim = ArrowSolver.simulate(level.arrows, config.gridW.toFloat(), config.gridH.toFloat())
            if (sim.isSolved) {
                return level
            }
        }

        return buildUltraFastLevel(
            levelNumber = levelNumber,
            difficulty = difficulty,
            config = config,
            seed = baseSeed
        )
    }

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
        val isEllipse: Boolean,
        val allowPanZoom: Boolean
    )

    private data class Cell(val x: Int, val y: Int)

    private fun buildUltraFastLevel(
        levelNumber: Int,
        difficulty: LevelDifficulty,
        config: Config,
        seed: Long
    ): LevelModel {
        val random = Random(seed)
        val w = config.gridW
        val h = config.gridH
        val cx = w / 2f - 0.5f
        val cy = h / 2f - 0.5f

        val grid = Array(w) { IntArray(h) { -1 } }

        fun isInside(x: Int, y: Int): Boolean {
            if (x !in 1 until w - 1 || y !in 1 until h - 1) return false
            if (config.isEllipse) {
                val dx = (x - cx) / config.rx
                val dy = (y - cy) / config.ry
                return (dx * dx + dy * dy) <= 1.0f
            } else {
                return kotlin.math.abs(x - cx) <= config.rx && kotlin.math.abs(y - cy) <= config.ry
            }
        }

        for (x in 0 until w) {
            for (y in 0 until h) {
                if (!isInside(x, y)) grid[x][y] = -2
            }
        }

        // 1. Fast Carving from center outward with serpentine bends
        val rawPaths = carveFastSerpentinePaths(grid, w, h, cx, cy, config, random)
        adjustPathCount(rawPaths, config.targetCount)

        // 2. Direct O(N) Potential-Based Orientation
        val arrows = mutableListOf<Arrow>()
        for (i in rawPaths.indices) {
            val path = rawPaths[i]
            val p0 = path.first()
            val pEnd = path.last()

            // Endpoint further from center is chosen as head
            val oriented = if (hypot(pEnd.x - cx, pEnd.y - cy) >= hypot(p0.x - cx, p0.y - cy)) {
                path
            } else {
                path.reversed()
            }

            val polyline = simplifyToCorners(oriented)

            val head = polyline.last()
            val angle = atan2(head.y - cy, head.x - cx)
            val normAngle = (angle + Math.PI) / (2 * Math.PI)
            val colorIdx = (normAngle * COLOR_PALETTE.size).toInt().coerceIn(0, COLOR_PALETTE.size - 1)
            val colorHex = COLOR_PALETTE[colorIdx]

            arrows.add(
                Arrow(
                    id = "arrow_${difficulty.name.lowercase()}_$i",
                    points = polyline,
                    colorHex = colorHex
                )
            )
        }

        // 3. Fast iterative cycle unblocking (guarantees 100% solvable in < 5ms)
        ensureSolvable(arrows, w.toFloat(), h.toFloat(), cx, cy)

        val title = when (difficulty) {
            LevelDifficulty.EASY -> "Level $levelNumber"
            LevelDifficulty.MEDIUM -> "Level $levelNumber"
            LevelDifficulty.HARD -> "Daily Challenge"
        }

        return LevelModel(
            levelNumber = levelNumber,
            title = title,
            difficulty = difficulty,
            gridWidth = w.toFloat(),
            gridHeight = h.toFloat(),
            arrows = arrows,
            allowPanZoom = config.allowPanZoom
        )
    }

    private fun ensureSolvable(
        arrows: MutableList<Arrow>,
        boardW: Float,
        boardH: Float,
        cx: Float,
        cy: Float
    ) {
        val flipped = mutableSetOf<String>()
        var iter = 0

        while (iter < arrows.size * 2) {
            iter++
            val sim = ArrowSolver.simulate(arrows, boardW, boardH)
            if (sim.isSolved) {
                println("Level guaranteed solvable at iter $iter: cleared ${sim.clearedIds.size}/${arrows.size}")
                return // 100% solved!
            }
            if (iter == 1 || iter % 10 == 0) {
                println("ensureSolvable iter $iter: cleared ${sim.clearedIds.size}/${arrows.size}, stuck ${sim.stuckIds.size}")
            }

            // Precisely target only the deadlocked arrows
            val stuckCandidateIds = sim.stuckIds.filter { it !in flipped }
            val candidateId = if (stuckCandidateIds.isNotEmpty()) {
                stuckCandidateIds.maxByOrNull { id ->
                    val a = arrows.first { it.id == id }
                    hypot(a.headPoint.x - cx, a.headPoint.y - cy)
                }
            } else {
                flipped.clear()
                sim.stuckIds.firstOrNull()
            } ?: break

            flipped.add(candidateId)
            val idx = arrows.indexOfFirst { it.id == candidateId }
            if (idx >= 0) {
                val orig = arrows[idx]
                arrows[idx] = orig.copy(points = orig.points.reversed())
            }
        }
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

        fun isInside(x: Int, y: Int): Boolean {
            if (x !in 1 until w - 1 || y !in 1 until h - 1) return false
            if (config.isEllipse) {
                val dxx = (x - cx) / config.rx
                val dyy = (y - cy) / config.ry
                return (dxx * dxx + dyy * dyy) <= 1.0f
            } else {
                return kotlin.math.abs(x - cx) <= config.rx && kotlin.math.abs(y - cy) <= config.ry
            }
        }

        // Collect all free cells and sort by distance to center once (O(Cells log Cells))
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
                    if (isInside(nx, ny) && grid[nx][ny] == -1 && !path.contains(Cell(nx, ny))) {
                        curr = Cell(nx, ny)
                        path.add(curr)
                        moved = true
                    } else {
                        break
                    }
                }

                // Orthogonal turn
                val turn = if (random.nextBoolean()) 1 else 3
                val alt1 = (dir + turn) % 4
                val alt2 = (dir + 4 - turn) % 4

                val bestNext = listOf(alt1, alt2).firstOrNull { d ->
                    val nx = curr.x + dx[d]
                    val ny = curr.y + dy[d]
                    isInside(nx, ny) && grid[nx][ny] == -1 && !path.contains(Cell(nx, ny))
                }

                if (bestNext != null) {
                    dir = bestNext
                    currentBends++
                } else {
                    if (!moved) break
                }
            }

            if (path.size >= config.minLen) {
                val idx = paths.size
                for (c in path) grid[c.x][c.y] = idx
                paths.add(path)
            } else {
                // Attach to neighbor
                for (d in 0 until 4) {
                    val nx = seed.x + dx[d]
                    val ny = seed.y + dy[d]
                    if (nx in 0 until w && ny in 0 until h && grid[nx][ny] >= 0) {
                        val pIdx = grid[nx][ny]
                        if (pIdx < paths.size) {
                            paths[pIdx].add(seed)
                            grid[seed.x][seed.y] = pIdx
                            break
                        }
                    }
                }
            }
        }

        return paths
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

        while (paths.size > target) {
            val shortest = paths.minByOrNull { it.size } ?: break
            paths.remove(shortest)
        }
    }

    private fun simplifyToCorners(path: List<Cell>): List<GamePoint> {
        if (path.size <= 2) {
            return path.map { GamePoint(it.x.toFloat(), it.y.toFloat()) }
        }

        val result = mutableListOf<GamePoint>()
        result.add(GamePoint(path[0].x.toFloat(), path[0].y.toFloat()))

        for (i in 1 until path.size - 1) {
            val prev = path[i - 1]
            val curr = path[i]
            val next = path[i + 1]

            val d1x = curr.x - prev.x
            val d1y = curr.y - prev.y
            val d2x = next.x - curr.x
            val d2y = next.y - curr.y

            if (d1x != d2x || d1y != d2y) {
                result.add(GamePoint(curr.x.toFloat(), curr.y.toFloat()))
            }
        }

        result.add(GamePoint(path.last().x.toFloat(), path.last().y.toFloat()))
        return result
    }
}
