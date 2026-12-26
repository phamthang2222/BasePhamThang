package com.phamthang.base.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectDirectorTest {

    private class FakeModel(val part: String) : EffectModel {
        var isShown = false
        override fun show(
            center: Vec3, right: Vec3, up: Vec3, normal: Vec3, radius: Float, brightness: Float, phase: Float
        ) {
            isShown = true
            assertTrue(listOf(center.x, center.y, right.x, up.y, normal.z, radius, brightness).all(Float::isFinite))
        }

        override fun showAlong(size: Float, brightness: Float, spine: (behindHead: Float) -> Joint) {
            isShown = true
            for (bone in 0..20) {
                val joint = spine(bone * 0.08f * size)
                assertTrue(listOf(joint.position.x, joint.position.z, joint.scale).all(Float::isFinite))
                assertEquals(1f, joint.forward.length, 0.01f)
                assertEquals(1f, joint.back.length, 0.01f)
                assertEquals(0f, joint.forward dot joint.back, 0.01f)
            }
        }

        override fun hide() {
            isShown = false
        }
    }

    private val models = Effect.entries.associateWith { mutableListOf<FakeModel>() }
    private val circles = models.getValue(Effect.MAGIC_CIRCLE)
    private val lights = LightBatch()
    private val space = ViewSpace(2f, 4f)
    private var frame = 0

    private val director = EffectDirector { effect -> effect.design.newForms { newModel(effect, it) } }

    private fun newModel(effect: Effect, part: String) = FakeModel(part).also(models.getValue(effect)::add)

    private fun pose(gesture: HandGesture, x: Float) = HandPose(
        gesture, ViewPoint(x, 0.5f), ViewPoint(x, 0.4f), ViewPoint(x + 0.1f, 0.4f), ViewPoint(x, 0.47f), 0.15f,
        up = Vec3(0f, 1f, 0f), normal = Vec3(0f, 0f, 1f)
    )

    private fun run(frames: Int, effect: Effect, gesture: HandGesture?, x: (Int) -> Float = { 0.5f }) =
        repeat(frames) {
            lights.clear()
            director.update(frame++ * STEP, STEP, gesture?.let { g -> pose(g, x(it)) }, effect, space, lights)
            val used = lights.vertices.take(lights.shapeCount * LightBatch.FLOATS_PER_SHAPE)
            assertTrue("Broken vertex in frame $frame", used.all(Float::isFinite))
            assertTrue("Too many shapes in frame $frame", lights.shapeCount < lights.capacity)
        }

    private fun isAnythingShown() = lights.shapeCount > 0 || models.values.flatten().any { it.isShown }

    @Test
    fun `draws nothing without a hand`() {
        for (effect in Effect.entries) run(5, effect, gesture = null)
        assertFalse(isAnythingShown())
    }

    @Test
    fun `every effect has a form for every gesture, which fades away with the hand`() {
        for (effect in Effect.entries) {
            for (gesture in HandGesture.entries) {
                run(20, effect, gesture)
                assertTrue("$effect $gesture", isAnythingShown())
                run(90, effect, gesture = null)
                assertFalse("$effect $gesture", isAnythingShown())
            }
        }
    }

    @Test
    fun `choosing another effect lets the last one fade out`() {
        run(20, Effect.MAGIC_CIRCLE, HandGesture.OPEN_PALM)
        assertTrue(circles.any { it.isShown })
        run(20, Effect.LIGHTNING, HandGesture.OPEN_PALM)
        assertFalse(circles.any { it.isShown })
        assertTrue(lights.shapeCount > 0)
    }

    @Test
    fun `opening a charged fist holds the palm back for the release`() {
        run(45, Effect.MAGIC_CIRCLE, HandGesture.FIST)
        val palmCircle = circles.single { it.part == Part.OPEN_PALM }
        run(10, Effect.MAGIC_CIRCLE, HandGesture.OPEN_PALM)
        assertTrue(lights.shapeCount > 0)
        assertFalse(palmCircle.isShown)
        run(20, Effect.MAGIC_CIRCLE, HandGesture.OPEN_PALM)
        assertTrue(palmCircle.isShown)
    }

    @Test
    fun `a fist that was barely closed opens without a release`() {
        run(5, Effect.MAGIC_CIRCLE, HandGesture.FIST)
        run(2, Effect.MAGIC_CIRCLE, HandGesture.OPEN_PALM)
        assertTrue(circles.single { it.part == Part.OPEN_PALM }.isShown)
    }

    @Test
    fun `every effect asks for as many models as it says`() {
        for (effect in Effect.entries) run(1, effect, gesture = null)
        assertEquals(Effect.entries.associateWith { it.design.modelCount }, models.mapValues { it.value.size })
    }

    @Test
    fun `every gesture shows shapes of its own`() {
        for (effect in Effect.entries) {
            for (gesture in HandGesture.entries) {
                run(20, effect, gesture)
                val parts = models.getValue(effect).filter { it.isShown }.map { it.part }
                assertTrue("$effect $gesture $parts", parts.isNotEmpty())
                assertTrue("$effect $gesture $parts", parts.all { it.startsWith(gesture.name.lowercase()) })
                run(90, effect, gesture = null)
            }
        }
    }

    @Test
    fun `there is room for two hands that go off at once`() {
        for (effect in Effect.entries) {
            run(45, effect, HandGesture.FIST)
            var most = 0
            repeat(40) {
                run(1, effect, HandGesture.OPEN_PALM)
                most = maxOf(most, lights.shapeCount)
            }
            assertTrue("$effect $most", most * 2 < lights.capacity)
            run(90, effect, gesture = null)
        }
    }

    @Test
    fun `the star brush leaves a longer trail the further it goes`() {
        run(30, Effect.STARS, HandGesture.ONE_FINGER)
        val resting = lights.shapeCount
        run(30, Effect.STARS, HandGesture.ONE_FINGER, x = { 0.1f + it * 0.025f })
        assertTrue("$resting, ${lights.shapeCount}", lights.shapeCount > resting + 40)
    }

    @Test
    fun `a full batch ignores more shapes`() {
        val small = LightBatch(capacity = 5)
        repeat(9) { small.spot(0f, 0f, 1f, LightColor(1f, 1f, 1f), 1f) }
        assertEquals(5, small.shapeCount)
    }

    private companion object {
        const val STEP = 1 / 30f
    }
}
