package com.phamthang.base.data.hand

import com.phamthang.base.camera.UprightImage
import com.phamthang.base.domain.hand.HandObservation

/** Finds a hand in camera images. Call it from one background thread. */
interface HandDetector {
    fun detect(image: UprightImage, timeMillis: Long): Result<HandObservation?>
    fun close()
}
