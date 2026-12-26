package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint

/** An effect that a hand carries. The next frame starts from the state the last one left. */
interface HandEffect {

    /** True while the effect still needs the screen for itself after its gesture has ended. */
    val isFinishing: Boolean get() = false

    /**
     * Moves the effect on by one frame and adds its light to [lights].
     *
     * Also called while the gesture is not shown, so that the effect can fade out.
     */
    fun update(frame: EffectFrame, lights: LightBatch)

    fun destroy() = Unit
}

class EffectFrame(
    /** Time since the effects started, in seconds. */
    val time: Float,
    /** Time since the previous frame, in seconds. */
    val step: Float,
    /** The hand while it makes the gesture of this effect, or null. */
    val hand: HandInSpace?,
    /** What the hand is doing now, also when that is not the gesture of this effect. */
    val gesture: HandGesture?
)

/** A [HandPose] in the coordinates of the scene. */
class HandInSpace(pose: HandPose, space: ViewSpace) {
    val center = space.locate(pose.center)
    val indexTip = space.locate(pose.indexTip)
    val middleTip = space.locate(pose.middleTip)

    /** Length of the palm. Effects scale with it, so they grow as the hand comes closer. */
    val size = pose.size * space.height
    val up = pose.up
    val normal = pose.normal
}

/** Size of the visible area at the distance where effects are placed. */
data class ViewSpace(val width: Float, val height: Float) {

    fun locate(point: ViewPoint) = Vec3((point.x - 0.5f) * width, (0.5f - point.y) * height, 0f)
}
