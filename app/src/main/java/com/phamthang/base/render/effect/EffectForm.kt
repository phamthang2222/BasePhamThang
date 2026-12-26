package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint

/** What an effect looks like for one gesture. The next frame starts from the state the last one left. */
interface EffectForm {

    /** True while the form still needs the screen for itself after its gesture has ended. */
    val isFinishing: Boolean get() = false

    /**
     * Moves the form on by one frame and adds its light to [lights].
     *
     * Also called while the gesture is not shown, so that the form can fade out.
     */
    fun update(frame: EffectFrame, lights: LightBatch)
}

/** Shows several forms as one. */
class CombinedForm(private vararg val forms: EffectForm) : EffectForm {
    override val isFinishing: Boolean get() = forms.any { it.isFinishing }
    override fun update(frame: EffectFrame, lights: LightBatch) = forms.forEach { it.update(frame, lights) }
}

class EffectFrame(
    /** Time since the effects started, in seconds. */
    val time: Float,
    /** Time since the previous frame, in seconds. */
    val step: Float,
    /** The hand while it makes the gesture of this form, or null. */
    val hand: HandInSpace?,
    /** What the hand is doing now, also when that is not the gesture of this form. */
    val gesture: HandGesture?,
    val space: ViewSpace
)

/** A [HandPose] in the coordinates of the scene. */
class HandInSpace(pose: HandPose, space: ViewSpace) {
    val center = space.locate(pose.center)
    val indexTip = space.locate(pose.indexTip)
    val middleTip = space.locate(pose.middleTip)
    val indexBase = space.locate(pose.indexBase)

    /** Length of the palm. Effects scale with it, so they grow as the hand comes closer. */
    val size = pose.size * space.height
    val up = pose.up
    val normal = pose.normal
    val right = up cross normal

    /** A point on the palm, in palm lengths from its centre. */
    fun onPalm(x: Float, y: Float): Vec3 = center + (right * x + up * y) * size
}

/** Size of the visible area at the distance where effects are placed. */
data class ViewSpace(val width: Float, val height: Float) {

    fun locate(point: ViewPoint) = Vec3((point.x - 0.5f) * width, (0.5f - point.y) * height, 0f)

    companion object {
        /** How far the viewer is from the distance where effects are placed. */
        const val VIEWER_DISTANCE = 5f
    }
}

/** How much bigger things look at this place than at the distance where effects are placed. */
internal val Vec3.nearness: Float get() = ViewSpace.VIEWER_DISTANCE / (ViewSpace.VIEWER_DISTANCE - z)

/** Where the viewer sees this point. Lights are flat, so they need it to follow a shape with depth. */
internal fun Vec3.onScreen() = Vec3(x * nearness, y * nearness, 0f)

/** Fades a form in and out with its hand, and remembers where the hand was last seen. */
class Presence(private val fadeInSeconds: Float = 0.2f, private val fadeOutSeconds: Float = 0.2f) {

    /** 0 while hidden, 1 when fully shown. */
    var glow = 0f
        private set

    private var lastHand: HandInSpace? = null

    /** Returns the hand to draw the form on, or null while there is nothing to draw. */
    fun update(frame: EffectFrame): HandInSpace? {
        lastHand = frame.hand ?: lastHand
        val seconds = if (frame.hand != null) fadeInSeconds else fadeOutSeconds
        glow = approach(glow, if (frame.hand != null) 1f else 0f, frame.step / seconds)
        return lastHand.takeIf { glow > 0f }
    }
}

/** Fills up while a fist is held, and goes off when the hand opens. */
class FistCharge {

    /** How full the charge is, from 0 to 1. */
    var level = 0f
        private set

    /** Time since the charge last went off, in seconds. */
    var sinceRelease = Float.MAX_VALUE
        private set

    /** The palm waits a moment before it shows its own form, so that the release can be seen. */
    val isReleasing: Boolean get() = sinceRelease < HOLD_SECONDS

    /** Returns true in the frame in which the charge goes off. */
    fun update(frame: EffectFrame): Boolean {
        sinceRelease += frame.step
        if (frame.hand != null) {
            level = approach(level, 1f, frame.step / CHARGE_SECONDS)
        } else if (frame.gesture == HandGesture.OPEN_PALM && level > LEVEL_TO_RELEASE) {
            level = 0f
            sinceRelease = 0f
            return true
        } else {
            level = approach(level, 0f, frame.step / FADE_SECONDS)
        }
        return false
    }

    private companion object {
        const val CHARGE_SECONDS = 1.4f
        const val LEVEL_TO_RELEASE = 0.35f
        const val FADE_SECONDS = 0.3f
        const val HOLD_SECONDS = 0.55f
    }
}
