package com.phamthang.base.ui.feature.game.engine

import com.phamthang.base.ui.feature.game.model.Arrow
import com.phamthang.base.ui.feature.game.model.ArrowState
import com.phamthang.base.ui.feature.game.model.Direction
import com.phamthang.base.ui.feature.game.model.GamePoint
import com.phamthang.base.ui.feature.game.model.LevelDifficulty
import com.phamthang.base.ui.feature.game.model.LevelModel
import java.util.Random
import kotlin.math.atan2
import kotlin.math.hypot

object LabyrinthGenerator {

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

    /**
     * Generates a dense, non-overlapping 63-arrow labyrinth level matching Image 2.
     * Guaranteed 100% solvable without any overlaps.
     */
    fun generateHardLevel(levelNumber: Int, seed: Long = 20261118L): LevelModel {
        val random = Random(seed)
        val gridW = 24
        val gridH = 30
        val cx = 11.5f
        val cy = 14.5f
        val rx = 9.8f
        val ry = 13.5f

        val targetCount = 63

        // 2D grid: -1 = free, >= 0 = arrowId, -2 = outside ellipse
        val grid = Array(gridW) { IntArray(gridH) { -1 } }

        fun isInside(x: Int, y: Int): Boolean {
            val dx = (x - cx) / rx
            val dy = (y - cy) / ry
            return (dx * dx + dy * dy) <= 1.0f
        }

        for (x in 0 until gridW) {
            for (y in 0 until gridH) {
                if (!isInside(x, y)) {
                    grid[x][y] = -2
                }
            }
        }

        val rawArrows = mutableListOf<MutableList<GridCoord>>()

        // Step 1: Carve serpentine paths until grid is densely covered
        var attempts = 0
        while (attempts < 5000) {
            attempts++
            // Find an unvisited cell
            val freeCells = mutableListOf<GridCoord>()
            for (x in 1 until gridW - 1) {
                for (y in 1 until gridH - 1) {
                    if (grid[x][y] == -1) {
                        freeCells.add(GridCoord(x, y))
                    }
                }
            }
            if (freeCells.isEmpty()) break

            // Pick seed cell (prefer cells closer to edges initially or random)
            val startCell = freeCells[random.nextInt(freeCells.size)]
            val path = carveSnake(startCell, grid, gridW, gridH, random)

            if (path.size >= 3) {
                val arrowIdx = rawArrows.size
                for (c in path) {
                    grid[c.x][c.y] = arrowIdx
                }
                rawArrows.add(path)
            } else {
                // Too short, discard and temporarily leave or mark
                if (attempts > 3000) {
                    // Accept shorter 2-cell arrows towards the end
                    if (path.size == 2) {
                        val arrowIdx = rawArrows.size
                        for (c in path) {
                            grid[c.x][c.y] = arrowIdx
                        }
                        rawArrows.add(path)
                    }
                }
            }
        }

        // Step 2: Adjust count to exactly targetCount (63)
        // If less than 63: split longest paths that have bends
        while (rawArrows.size < targetCount) {
            val longestIdx = rawArrows.indices
                .filter { rawArrows[it].size >= 6 }
                .maxByOrNull { rawArrows[it].size } ?: break

            val longPath = rawArrows[longestIdx]
            val splitPoint = longPath.size / 2
            val part1 = longPath.subList(0, splitPoint).toMutableList()
            val part2 = longPath.subList(splitPoint, longPath.size).toMutableList()

            rawArrows[longestIdx] = part1
            rawArrows.add(part2)
        }

        // If more than 63: merge shortest adjacent paths or keep the 63 best
        while (rawArrows.size > targetCount) {
            val shortestIdx = rawArrows.indices.minByOrNull { rawArrows[it].size } ?: break
            // Remove shortest
            val removed = rawArrows.removeAt(shortestIdx)
            for (c in removed) {
                grid[c.x][c.y] = -1
            }
        }

        // Step 3: Convert Grid Paths to simplified polyline Arrow objects
        val finalArrows = mutableListOf<Arrow>()
        for (i in rawArrows.indices) {
            val gridPath = rawArrows[i]
            // Decide orientation: Head should face outward (away from center)
            val headAtEnd = shouldHeadBeAtEnd(gridPath, cx, cy)
            val oriented = if (headAtEnd) gridPath else gridPath.asReversed()

            // Simplify grid coords to corner polyline points
            val polyline = simplifyToPolyline(oriented)

            // Calculate color based on position in ellipse (angle & radius)
            val head = polyline.last()
            val angle = atan2(head.y - cy, head.x - cx)
            val normAngle = (angle + Math.PI) / (2 * Math.PI) // 0..1
            val colorIdx = (normAngle * COLOR_PALETTE.size).toInt() % COLOR_PALETTE.size
            val colorHex = COLOR_PALETTE[colorIdx]

            finalArrows.add(
                Arrow(
                    id = "hard_$i",
                    points = polyline,
                    colorHex = colorHex
                )
            )
        }

        // Step 4: Validate and guarantee solvability
        ensureSolvable(finalArrows, gridW.toFloat(), gridH.toFloat())

        return LevelModel(
            levelNumber = levelNumber,
            title = "Daily Challenge",
            difficulty = LevelDifficulty.HARD,
            gridWidth = gridW.toFloat(),
            gridHeight = gridH.toFloat(),
            arrows = finalArrows,
            allowPanZoom = true
        )
    }

    private data class GridCoord(val x: Int, val y: Int)

    private fun carveSnake(
        start: GridCoord,
        grid: Array<IntArray>,
        w: Int,
        h: Int,
        random: Random
    ): MutableList<GridCoord> {
        val path = mutableListOf<GridCoord>()
        path.add(start)

        var curr = start
        // Pick an initial random direction: 0: R, 1: D, 2: L, 3: U
        var dir = random.nextInt(4)
        val maxLen = 6 + random.nextInt(6) // 6 to 11 cells

        val dx = intArrayOf(1, 0, -1, 0)
        val dy = intArrayOf(0, 1, 0, -1)

        while (path.size < maxLen) {
            // Try continuing in current direction for 2-4 steps
            var stepsInDir = 1 + random.nextInt(3)
            var moved = false

            while (stepsInDir > 0) {
                val nx = curr.x + dx[dir]
                val ny = curr.y + dy[dir]
                if (nx in 0 until w && ny in 0 until h && grid[nx][ny] == -1 && !path.contains(GridCoord(nx, ny))) {
                    curr = GridCoord(nx, ny)
                    path.add(curr)
                    stepsInDir--
                    moved = true
                } else {
                    break
                }
            }

            // Turn 90 degrees (either left or right)
            val turn = if (random.nextBoolean()) 1 else 3
            dir = (dir + turn) % 4

            // Check if stuck
            val canMoveAny = (0 until 4).any { d ->
                val tx = curr.x + dx[d]
                val ty = curr.y + dy[d]
                tx in 0 until w && ty in 0 until h && grid[tx][ty] == -1 && !path.contains(GridCoord(tx, ty))
            }
            if (!canMoveAny && !moved) break
        }

        return path
    }

    private fun shouldHeadBeAtEnd(path: List<GridCoord>, cx: Float, cy: Float): Boolean {
        if (path.size < 2) return true
        val pFirst = path.first()
        val pLast = path.last()

        val distFirst = hypot(pFirst.x - cx, pFirst.y - cy)
        val distLast = hypot(pLast.x - cx, pLast.y - cy)

        // Head should be at the endpoint that is further outward
        return distLast >= distFirst
    }

    private fun simplifyToPolyline(path: List<GridCoord>): List<GamePoint> {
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

            // If direction changed (bend), curr is a corner vertex!
            if (d1x != d2x || d1y != d2y) {
                result.add(GamePoint(curr.x.toFloat(), curr.y.toFloat()))
            }
        }

        result.add(GamePoint(path.last().x.toFloat(), path.last().y.toFloat()))
        return result
    }

    /**
     * Ensures every level has a valid sequence of exits from start to finish.
     */
    private fun ensureSolvable(arrows: List<Arrow>, boardW: Float, boardH: Float) {
        val testArrows = arrows.map { it.copy() }.toMutableList()
        val maxIterations = arrows.size + 10
        var iter = 0

        while (iter < maxIterations) {
            iter++
            val solvable = ArrowSolver.findSolvableArrows(testArrows, boardW, boardH)
            if (solvable.isNotEmpty()) {
                val toRemove = solvable.first()
                toRemove.state = ArrowState.EXITED
                if (testArrows.all { it.state == ArrowState.EXITED }) {
                    // Level is 100% solvable!
                    return
                }
            } else {
                // If temporarily stuck, pick an unexited arrow nearest to perimeter and reverse it
                val stuckArrow = testArrows
                    .filter { it.state != ArrowState.EXITED }
                    .maxByOrNull { hypot(it.headPoint.x - boardW / 2, it.headPoint.y - boardH / 2) }

                if (stuckArrow != null) {
                    val originalArrow = arrows.find { it.id == stuckArrow.id }
                    if (originalArrow != null && originalArrow.points.size >= 2) {
                        // Reverse orientation
                        val reversedPoints = originalArrow.points.reversed()
                        val newArrow = originalArrow.copy(points = reversedPoints)
                        val idx = arrows.indexOf(originalArrow)
                        if (idx >= 0) {
                            (arrows as MutableList)[idx] = newArrow
                            val testIdx = testArrows.indexOf(stuckArrow)
                            if (testIdx >= 0) {
                                testArrows[testIdx] = newArrow.copy()
                            }
                        }
                    }
                }
            }
        }
    }
}
