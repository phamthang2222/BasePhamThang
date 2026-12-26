package com.phamthang.base.domain.hand

/** Where an open palm is on the screen and which way it faces. */
data class PalmPose(
    /** Centre of the palm in the view, from 0 at the left or top to 1 at the right or bottom. */
    val centerX: Float,
    val centerY: Float,
    /** Length of the palm, from the wrist to the middle finger, relative to the view height. */
    val size: Float,
    /** Unit vector from the wrist to the fingers. x is right, y is up, z is towards the viewer. */
    val up: Vec3,
    /** Unit vector out of the palm, on the side that the viewer sees. At a right angle to [up]. */
    val normal: Vec3
)
