package com.phamthang.base.domain.hand

/** The gestures that carry an effect. The thumb is ignored, as it is hard to read reliably. */
enum class HandGesture {
    /** Only the index finger is straight. */
    ONE_FINGER,

    /** The index and middle fingers are straight. */
    TWO_FINGERS,
    OPEN_PALM,
    FIST
}
