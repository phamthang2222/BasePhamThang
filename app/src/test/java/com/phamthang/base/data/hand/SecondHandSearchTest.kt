package com.phamthang.base.data.hand

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecondHandSearchTest {

    private val search = SecondHandSearch()
    private var time = 1_000L

    /** Returns in how many of the frames both hands were looked for. */
    private fun run(frames: Int, handCount: Int): Int = (0 until frames).count {
        time += 33
        search.isDue(time).also { search.onResult(handCount, time) }
    }

    @Test
    fun `always looks for two hands while there is none`() {
        assertEquals(20, run(20, handCount = 0))
    }

    @Test
    fun `looks for a second hand only now and then`() {
        run(1, handCount = 1)
        assertTrue(run(100, handCount = 1) in 8..11)
    }

    @Test
    fun `keeps looking for two hands while both are there`() {
        run(1, handCount = 2)
        assertEquals(50, run(50, handCount = 2))
    }

    @Test
    fun `keeps looking for a moment when one of two hands drops out`() {
        run(10, handCount = 2)
        assertEquals(20, run(20, handCount = 1))
        run(20, handCount = 1)
        assertTrue(run(30, handCount = 1) < 5)
    }
}
