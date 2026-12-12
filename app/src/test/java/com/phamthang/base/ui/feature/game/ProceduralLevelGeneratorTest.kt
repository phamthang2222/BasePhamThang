package com.phamthang.base.ui.feature.game

import com.phamthang.base.ui.feature.game.engine.ArrowSolver
import com.phamthang.base.ui.feature.game.engine.CollisionDetector
import com.phamthang.base.ui.feature.game.engine.ProceduralLevelGenerator
import com.phamthang.base.model.game.Arrow
import com.phamthang.base.model.game.ArrowSpeed
import com.phamthang.base.model.game.ArrowState
import com.phamthang.base.model.game.ArrowStyle
import com.phamthang.base.model.game.BoardShape
import com.phamthang.base.model.game.GamePoint
import com.phamthang.base.model.game.LevelCatalog
import com.phamthang.base.model.game.LevelDifficulty
import com.phamthang.base.model.game.LevelModel
import com.phamthang.base.repository.LevelRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class ProceduralLevelGeneratorTest {

    @Test
    fun testEasyMediumHardGeometryAnd100PercentSolvability() {
        for (levelNum in 1..5) {
            val easy = ProceduralLevelGenerator.generateLevel(levelNum, LevelDifficulty.EASY)
            assertValidLevel(easy, expectedCount = 14)

            val medium = ProceduralLevelGenerator.generateLevel(levelNum, LevelDifficulty.MEDIUM)
            assertValidLevel(medium, expectedCount = 26)
            val mediumInitialFree = ArrowSolver.findSolvableArrows(medium.arrows, medium.gridWidth, medium.gridHeight).size
            assertTrue("Medium level $levelNum initial free ($mediumInitialFree) should be <= 10", mediumInitialFree <= 10)

            val hard = ProceduralLevelGenerator.generateLevel(levelNum, LevelDifficulty.HARD)
            assertValidLevel(hard, expectedCount = 63)
            val hardInitialFree = ArrowSolver.findSolvableArrows(hard.arrows, hard.gridWidth, hard.gridHeight).size
            val maxAllowedFree = if (hard.boardShape == BoardShape.RECTANGLE) 15 else 22
            assertTrue("Hard level $levelNum (${hard.boardShape}) initial free ($hardInitialFree) should be <= $maxAllowedFree", hardInitialFree <= maxAllowedFree)
            assertTrue("Hard level $levelNum should have all 4 directions", hard.arrows.map { it.direction }.toSet().size == 4)
        }
    }

    @Test
    fun testAllCustomShapesForMediumAndHard() {
        val shapes = BoardShape.SPECIAL_SHAPES
        assertEquals(7, shapes.size)

        for (i in shapes.indices) {
            val levelNumber = i + 1
            val expectedShape = shapes[i]

            val medium = ProceduralLevelGenerator.generateLevel(levelNumber, LevelDifficulty.MEDIUM, targetArrows = 26)
            assertEquals(expectedShape, medium.boardShape)
            assertValidLevel(medium, expectedCount = 26)

            val hard = ProceduralLevelGenerator.generateLevel(levelNumber, LevelDifficulty.HARD, targetArrows = 63)
            assertEquals(expectedShape, hard.boardShape)
            assertValidLevel(hard, expectedCount = 63)
            assertTrue("Hard ${expectedShape.displayName} must contain all 4 directions", hard.arrows.map { it.direction }.toSet().size == 4)
        }
    }

    @Test
    fun testHardLevelGenerationPerformanceAndRepositoryCaching() = runBlocking {
        val repo = LevelRepository()

        // Warm up class loading once before timing
        ProceduralLevelGenerator.generateLevel(99, LevelDifficulty.EASY)

        val startCold = System.nanoTime()
        val level1 = repo.getLevel(1, LevelDifficulty.HARD)
        val coldMs = (System.nanoTime() - startCold) / 1_000_000L

        val startCache = System.nanoTime()
        val level2 = repo.getLevel(1, LevelDifficulty.HARD)
        val cacheMs = (System.nanoTime() - startCache) / 1_000_000L

        assertEquals(63, level1.totalArrowsCount)
        assertEquals(63, level2.totalArrowsCount)
        assertTrue("Cold generation for Hard level should be fast (< 250ms), was ${coldMs}ms", coldMs < 250L)
        assertTrue("Cached retrieval should be near-instant (< 10ms), was ${cacheMs}ms", cacheMs < 10L)
    }

    @Test
    fun testCollisionDetectorSelfBlockingAndMovingBypass() {
        // U-shaped arrow whose head points back into its own tail
        val selfBlockingU = Arrow(
            id = "u_self",
            points = listOf(
                GamePoint(2f, 2f),
                GamePoint(2f, 5f),
                GamePoint(5f, 5f),
                GamePoint(5f, 2f),
                GamePoint(3f, 2f) // Head pointing LEFT directly at (2f, 2f)
            )
        )
        val selfResult = CollisionDetector.checkExit(selfBlockingU, listOf(selfBlockingU), 10f, 10f)
        assertTrue("U-shaped arrow pointing at itself must be blocked", selfResult.isBlocked)
        assertEquals("u_self", selfResult.blockingArrow?.id)
        assertEquals(1.0f, selfResult.distanceToObstacle, 0.01f)

        // Arrow A blocked by Arrow B; once Arrow B is MOVING, Arrow A can exit freely
        val arrowA = Arrow(id = "a", points = listOf(GamePoint(1f, 3f), GamePoint(2f, 3f)))
        val arrowB = Arrow(id = "b", points = listOf(GamePoint(5f, 1f), GamePoint(5f, 5f)))

        val blocked = CollisionDetector.checkExit(arrowA, listOf(arrowA, arrowB), 10f, 10f)
        assertTrue(blocked.isBlocked)
        assertEquals("b", blocked.blockingArrow?.id)
        assertEquals(3.0f, blocked.distanceToObstacle, 0.01f)

        arrowB.state = ArrowState.MOVING
        val unblocked = CollisionDetector.checkExit(arrowA, listOf(arrowA, arrowB), 10f, 10f)
        assertFalse("MOVING arrow should not block arrows behind it", unblocked.isBlocked)
    }

    @Test
    fun test100LevelsCatalogAndProgressiveDifficulty() {
        val catalog = LevelCatalog.generate100Levels()
        assertEquals(100, catalog.size)
        assertEquals(1, catalog.first().levelNumber)
        assertEquals(100, catalog.last().levelNumber)
        assertEquals(LevelDifficulty.EASY, catalog.first().difficulty)
        assertEquals(LevelDifficulty.IMPOSSIBLE, catalog.last().difficulty)

        // Verify exact tier counts: 20 + 20 + 20 + 20 + 17 + 3 = 100
        val countsByTier = catalog.groupingBy { it.difficulty }.eachCount()
        assertEquals(20, countsByTier[LevelDifficulty.EASY])
        assertEquals(20, countsByTier[LevelDifficulty.MEDIUM])
        assertEquals(20, countsByTier[LevelDifficulty.HARD])
        assertEquals(20, countsByTier[LevelDifficulty.SUPER_HARD])
        assertEquals(17, countsByTier[LevelDifficulty.HELL])
        assertEquals(3, countsByTier[LevelDifficulty.IMPOSSIBLE])

        assertEquals("Abyss", catalog[97].customName)
        assertEquals("Oblivion", catalog[98].customName)
        assertEquals("Singularity", catalog[99].customName)
        assertEquals(56, catalog[60].arrowCount)  // Super Hard start
        assertEquals(74, catalog[79].arrowCount)  // Super Hard end
        assertEquals(78, catalog[80].arrowCount)  // Hell start
        assertEquals(98, catalog[96].arrowCount)  // Hell end
        assertEquals(105, catalog[97].arrowCount) // Impossible: Abyss
        assertEquals(112, catalog[98].arrowCount) // Impossible: Oblivion
        assertEquals(120, catalog[99].arrowCount) // Impossible: Singularity

        // Verify strictly non-decreasing difficulty and arrow count across all 100 levels
        for (i in 1 until catalog.size) {
            assertTrue(
                "Level ${catalog[i].levelNumber} difficulty should not regress",
                catalog[i].difficulty.ordinal >= catalog[i - 1].difficulty.ordinal
            )
            assertTrue(
                "Level ${catalog[i].levelNumber} arrow count should not regress",
                catalog[i].arrowCount >= catalog[i - 1].arrowCount
            )
        }

        // Verify representative milestones across all 6 tiers including the 3 final levels
        val milestones = listOf(1, 25, 50, 70, 90, 98, 99, 100).map { num -> catalog[num - 1] }
        for (item in milestones) {
            val generated = ProceduralLevelGenerator.generateLevel(
                levelNumber = item.levelNumber,
                difficulty = item.difficulty,
                targetArrows = item.arrowCount
            )
            val expectedTitle = if (item.customName != null) {
                "Lv. ${item.levelNumber} • ${item.customName}"
            } else {
                "Level ${item.levelNumber}"
            }
            assertEquals(expectedTitle, generated.title)
            assertValidLevel(generated, expectedCount = item.arrowCount)

            if (item.levelNumber == 100) {
                val depth = computeWaveDepth(generated)
                assertTrue("Singularity (Lv 100) must have deep dependency chain (maxDepth >= 6), was $depth", depth >= 6)
            }
        }
    }

    @Test
    fun testArrowStylesAndSpeedsApplyCleanly() = runBlocking {
        assertEquals(10, ArrowStyle.entries.size)
        for (style in ArrowStyle.entries) {
            assertTrue("Style ${style.displayName} must have >= 6 palette colors", style.palette.size >= 6)
            assertTrue(style.previewPrimaryHex.startsWith("#"))
            assertTrue(style.previewSecondaryHex.startsWith("#"))
            for (hex in style.palette) {
                assertTrue("Invalid hex $hex in ${style.displayName}", hex.matches(Regex("^#[0-9A-Fa-f]{6}$")))
            }
        }

        assertTrue(
            "Fast exit speed must be quicker than Normal",
            ArrowSpeed.FAST.exitDurationMs < ArrowSpeed.NORMAL.exitDurationMs
        )
        assertTrue(
            "Fast blocked bounce must be quicker than Normal",
            ArrowSpeed.FAST.blockedDurationMs < ArrowSpeed.NORMAL.blockedDurationMs
        )

        val repo = LevelRepository()
        val neonLevel = repo.getLevel(1, LevelDifficulty.EASY, arrowStyle = ArrowStyle.NEON)
        assertTrue(neonLevel.arrows.all { it.colorHex in ArrowStyle.NEON.palette })

        val goldLevel = repo.getLevel(1, LevelDifficulty.EASY, arrowStyle = ArrowStyle.GOLD)
        assertTrue(goldLevel.arrows.all { it.colorHex in ArrowStyle.GOLD.palette })
    }

    private fun computeWaveDepth(level: LevelModel): Int {
        val remaining = level.arrows.map { it.copy(state = ArrowState.IDLE) }.toMutableList()
        var waves = 0
        while (remaining.isNotEmpty()) {
            val freeWave = ArrowSolver.findSolvableArrows(remaining, level.gridWidth, level.gridHeight)
            if (freeWave.isEmpty()) break
            waves++
            val freeIds = freeWave.map { it.id }.toSet()
            remaining.removeAll { it.id in freeIds }
        }
        return waves
    }

    private fun assertValidLevel(level: LevelModel, expectedCount: Int) {
        val tolerance = (expectedCount * 0.08f).toInt().coerceAtLeast(3)
        assertTrue(
            "Arrow count (${level.totalArrowsCount}) for ${level.title} (${level.boardShape}) should be near $expectedCount (±$tolerance)",
            level.totalArrowsCount in (expectedCount - tolerance)..(expectedCount + tolerance)
        )

        // Verify strictly orthogonal segments & no duplicate grid cell occupancy
        val occupiedCells = HashSet<Pair<Int, Int>>()
        for (arrow in level.arrows) {
            assertTrue("Arrow ${arrow.id} must have >= 2 points", arrow.points.size >= 2)
            for (i in 0 until arrow.points.size - 1) {
                val a = arrow.points[i]
                val b = arrow.points[i + 1]
                val ax = a.x.roundToInt()
                val ay = a.y.roundToInt()
                val bx = b.x.roundToInt()
                val by = b.y.roundToInt()
                val isOrtho = (ax == bx) xor (ay == by)
                assertTrue("Diagonal or zero-length segment in ${arrow.id}: $a -> $b", isOrtho)

                val stepX = if (bx > ax) 1 else if (bx < ax) -1 else 0
                val stepY = if (by > ay) 1 else if (by < ay) -1 else 0
                var cx = ax
                var cy = ay
                if (i == 0) {
                    assertTrue("Overlapping cell ($cx, $cy) in ${level.title}", occupiedCells.add(cx to cy))
                }
                while (cx != bx || cy != by) {
                    cx += stepX
                    cy += stepY
                    assertTrue("Overlapping cell ($cx, $cy) in ${level.title}", occupiedCells.add(cx to cy))
                }
            }

            // Ensure no single arrow self-blocks
            val selfRes = CollisionDetector.checkExit(arrow, listOf(arrow), level.gridWidth, level.gridHeight)
            assertFalse("Arrow ${arrow.id} in ${level.title} must not self-block", selfRes.isBlocked)
        }

        // Verify 100% solvability
        val solution = ArrowSolver.solvePath(level.arrows, level.gridWidth, level.gridHeight)
        assertNotNull("${level.title} (${level.difficulty}) must have a valid solution", solution)
        assertEquals(level.totalArrowsCount, solution!!.size)
    }
}
