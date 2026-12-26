package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.Vec3
import org.junit.Assert.assertEquals
import org.junit.Test

class CurveTest {

    private val corner = Curve(listOf(Vec3(0f, 0f, 0f), Vec3(-2f, 0f, 0f), Vec3(-2f, -2f, 0f)))

    @Test
    fun `measures the way around a corner`() {
        assertEquals(4f, corner.length, 0.001f)
        assertEquals(Vec3(-1f, 0f, 0f), corner.at(1f))
        assertEquals(Vec3(-2f, -1f, 0f), corner.at(3f))
        assertEquals(Vec3(-2f, -2f, 0f), corner.at(9f))
    }

    @Test
    fun `the head looks away from the body and the tail follows the path`() {
        val spine = corner.spine(size = 2f) { Vec3(0f, 1f, 0f) }
        assertEquals(1f, spine(0f).forward.x, 0.001f)
        assertEquals(1f, spine(0f).back.y, 0.001f)
        assertEquals(1f, spine(3f).forward.y, 0.001f)
    }

    @Test
    fun `a body that is longer than its path ends where the path ends`() {
        val spine = corner.spine(size = 2f) { Vec3(0f, 1f, 0f) }
        assertEquals(1f, spine(1f).scale, 0.001f)
        assertEquals(0f, spine(4.5f).scale, 0.001f)
    }
}
