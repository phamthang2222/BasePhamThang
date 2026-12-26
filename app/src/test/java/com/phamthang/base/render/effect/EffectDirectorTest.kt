package com.phamthang.base.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectChoice
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EffectDirectorTest {

    /** Stands in for the magic circle, which needs a GPU. */
    private class Recorder : HandEffect {
        var isShown = false
        override fun update(frame: EffectFrame, lights: LightBatch) {
            isShown = frame.hand != null
        }
    }

    private val palmEffect = Recorder()
    private val director = EffectDirector(
        mapOf(
            Effect.STAR_BRUSH to StarBrush(Random(1)),
            Effect.LIGHTNING to Lightning(Random(2)),
            Effect.MAGIC_CIRCLE to palmEffect,
            Effect.ENERGY_ORB to EnergyOrb(Random(3))
        )
    )
    private val lights = LightBatch()
    private val space = ViewSpace(2f, 4f)
    private var frame = 0

    private fun pose(gesture: HandGesture, x: Float = 0.5f): HandPose {
        val point = ViewPoint(x, 0.5f)
        return HandPose(
            gesture, point, point, ViewPoint(x + 0.1f, 0.5f), 0.15f, Vec3(0f, 1f, 0f), Vec3(0f, 0f, 1f)
        )
    }

    private fun run(
        frames: Int,
        gesture: HandGesture?,
        choice: EffectChoice = EffectChoice.DEFAULT,
        x: (Int) -> Float = { 0.5f }
    ) = repeat(frames) {
        lights.clear()
        director.update(frame++ * STEP, STEP, gesture?.let { g -> pose(g, x(it)) }, choice, space, lights)
        val used = lights.vertices.take(lights.shapeCount * LightBatch.FLOATS_PER_SHAPE)
        assertTrue("Broken vertex in frame $frame", used.all(Float::isFinite))
    }

    @Test
    fun `draws nothing without a hand`() {
        run(10, gesture = null)
        assertEquals(0, lights.shapeCount)
    }

    @Test
    fun `every gesture lights up and fades away`() {
        for (gesture in listOf(HandGesture.ONE_FINGER, HandGesture.TWO_FINGERS, HandGesture.FIST)) {
            run(20, gesture)
            assertTrue("$gesture", lights.shapeCount > 0)
            run(90, gesture = null)
            assertEquals("$gesture", 0, lights.shapeCount)
        }
    }

    @Test
    fun `shows nothing for a gesture that is turned off`() {
        run(20, HandGesture.TWO_FINGERS, EffectChoice.DEFAULT.next(HandGesture.TWO_FINGERS))
        assertEquals(0, lights.shapeCount)
    }

    @Test
    fun `opening a charged fist sets off a blast before the palm effect`() {
        run(45, HandGesture.FIST)
        run(3, HandGesture.OPEN_PALM)
        assertTrue(lights.shapeCount > 0)
        assertFalse(palmEffect.isShown)
        run(20, HandGesture.OPEN_PALM)
        assertTrue(palmEffect.isShown)
    }

    @Test
    fun `an uncharged fist opens without a blast`() {
        run(5, HandGesture.FIST)
        run(2, HandGesture.OPEN_PALM)
        assertTrue(palmEffect.isShown)
    }

    @Test
    fun `the brush leaves a longer trail the further it goes`() {
        run(30, HandGesture.ONE_FINGER, x = { 0.5f })
        val resting = lights.shapeCount
        run(30, HandGesture.ONE_FINGER, x = { 0.1f + it * 0.025f })
        assertTrue("$resting, ${lights.shapeCount}", lights.shapeCount > resting + 40)
    }

    @Test
    fun `stops at the capacity instead of overflowing`() {
        val small = LightBatch(capacity = 5)
        repeat(9) { small.spot(0f, 0f, 1f, LightColor(1f, 1f, 1f), 1f) }
        assertEquals(5, small.shapeCount)
    }

    private companion object {
        const val STEP = 1 / 30f
    }
}
