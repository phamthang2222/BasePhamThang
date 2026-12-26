package com.phamthang.base.render.effect

import com.phamthang.base.domain.hand.Vec3

/** One copy of a shape that was modelled in Blender. Its radius there is 1. */
interface EffectModel {

    /**
     * Shows the shape until [hide] is called. The three axes are unit vectors.
     *
     * @param brightness 1 is the brightness that was set in Blender
     * @param phase how far the shape has moved, in seconds of its own animation. May be negative.
     */
    fun show(center: Vec3, right: Vec3, up: Vec3, normal: Vec3, radius: Float, brightness: Float, phase: Float)

    /**
     * Bends a shape with a spine and shows it until [hide] is called.
     *
     * @param spine tells where a bone goes that lies this far behind the head, in units of the scene
     */
    fun showAlong(size: Float, brightness: Float, spine: (behindHead: Float) -> Joint)

    fun hide()
}

/**
 * Hands out a new copy of a shape from the Blender file of an effect. The file has a shape of its own
 * for every gesture, and `part` is how the names of its objects start.
 */
typealias NewModel = (part: String) -> EffectModel

/** The parts that every Blender file has. */
internal object Part {
    const val ONE_FINGER = "one_finger"
    const val TWO_FINGERS = "two_fingers"
    const val OPEN_PALM = "open_palm"
    const val FIST = "fist"
}

/** Shows the shape facing the same way as the palm. */
fun EffectModel.showOn(hand: HandInSpace, center: Vec3, radius: Float, brightness: Float, phase: Float) =
    show(center, hand.right, hand.up, hand.normal, radius, brightness, phase)

/** Shows the shape facing the viewer. */
fun EffectModel.showFlat(center: Vec3, radius: Float, brightness: Float, phase: Float) =
    show(center, Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f), Vec3(0f, 0f, 1f), radius, brightness, phase)
