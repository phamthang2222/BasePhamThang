package com.phamthang.base.render.effect

import kotlin.random.Random

/**
 * Basis for forms that fill up in a fist and go off when the hand opens.
 *
 * @param keepsStage whether other forms wait until all of the release is over, and not just its start
 */
abstract class ChargedForm(
    random: Random,
    colors: Pair<LightColor, LightColor>,
    private val keepsStage: Boolean = false
) : EffectForm {

    private val presence = Presence()
    private val charge = FistCharge()
    private val inflow = Inflow(random, colors)
    private val wave = ShockWave(outer = colors.first, inner = colors.second)
    private var origin: HandInSpace? = null

    /** Grows faster as the charge fills up, so that shapes speed up smoothly. */
    protected var phase = 0f
        private set

    final override val isFinishing: Boolean get() = charge.isReleasing || (keepsStage && origin != null)

    final override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (charge.update(frame) && hand != null) {
            origin = hand
            wave.start(hand)
            inflow.clear()
            onRelease(hand, frame)
        }
        phase += frame.step * (1f + 3f * charge.level)
        inflow.update(frame.step, isFlowing = frame.hand != null)
        if (hand != null && !charge.isReleasing) {
            inflow.draw(hand.center, hand.size, presence.glow, lights)
            drawCharge(hand, ease(charge.level), presence.glow, frame, lights)
        } else {
            hideCharge()
        }
        wave.update(frame.step, lights)
        origin?.let { if (!drawRelease(it, charge.sinceRelease, frame, lights)) origin = null }
        drawAlways(frame, lights)
    }

    /**
     * Draws the form on a closed fist.
     *
     * @param full how full the charge is, from 0 to 1
     */
    protected abstract fun drawCharge(
        hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    )

    /** Hides the models that [drawCharge] shows. */
    protected abstract fun hideCharge()

    protected abstract fun onRelease(hand: HandInSpace, frame: EffectFrame)

    /**
     * Draws what comes out of the hand.
     *
     * @param age time since the release, in seconds
     * @return false once it is over. It has to hide its models by then.
     */
    protected abstract fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean

    /** Draws lights that live on by themselves, such as particles. */
    protected open fun drawAlways(frame: EffectFrame, lights: LightBatch) = Unit
}
