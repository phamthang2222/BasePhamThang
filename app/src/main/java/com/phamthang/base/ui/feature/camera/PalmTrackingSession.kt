package com.phamthang.base.ui.feature.camera

import android.os.SystemClock
import android.util.Log
import com.phamthang.base.camera.CameraFrame
import com.phamthang.base.camera.FrameConverter
import com.phamthang.base.data.hand.HandDetector
import com.phamthang.base.domain.hand.PalmPose
import com.phamthang.base.domain.hand.PalmTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** Follows an open palm through the camera frames. */
class PalmTrackingSession @Inject constructor(
    private val detector: HandDetector,
    private val tracker: PalmTracker
) {
    private val converter = FrameConverter(MAX_IMAGE_SIDE)
    private var isClosed = false
    private var hasFailed = false

    private val _palm = MutableStateFlow<PalmPose?>(null)
    val palm: StateFlow<PalmPose?> = _palm.asStateFlow()

    /** Blocks until the frame is processed. The camera drops the frames that arrive meanwhile. */
    @Synchronized
    fun onFrame(frame: CameraFrame, viewAspect: Float) {
        if (isClosed || hasFailed) return
        val time = SystemClock.uptimeMillis()
        val image = converter.convert(frame)
        val hand = detector.detect(image, time).getOrElse {
            Log.e(TAG, "Hand detection failed", it)
            hasFailed = true
            null
        }
        _palm.value = tracker.update(hand, image.width / image.height.toFloat(), viewAspect, time)
    }

    @Synchronized
    fun close() {
        isClosed = true
        detector.close()
    }

    private companion object {
        const val TAG = "PalmTrackingSession"
        const val MAX_IMAGE_SIDE = 512
    }
}
