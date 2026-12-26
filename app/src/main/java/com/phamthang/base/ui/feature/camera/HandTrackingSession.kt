package com.phamthang.base.ui.feature.camera

import android.os.SystemClock
import android.util.Log
import com.phamthang.base.camera.CameraFrame
import com.phamthang.base.camera.FrameConverter
import com.phamthang.base.data.hand.HandDetector
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.HandsTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** Follows both hands through the camera frames. */
class HandTrackingSession @Inject constructor(
    private val detector: HandDetector,
    private val tracker: HandsTracker
) {
    private val converter = FrameConverter(MAX_IMAGE_SIDE)
    private var isClosed = false
    private var hasFailed = false

    private val _hands = MutableStateFlow(emptyList<HandPose?>())

    /** Each hand keeps its place in the list, which is null while that hand makes no known gesture. */
    val hands: StateFlow<List<HandPose?>> = _hands.asStateFlow()

    /** Blocks until the frame is processed. The camera drops the frames that arrive meanwhile. */
    @Synchronized
    fun onFrame(frame: CameraFrame, viewAspect: Float) {
        if (isClosed || hasFailed) return
        val time = SystemClock.uptimeMillis()
        val image = converter.convert(frame)
        val observations = detector.detect(image, time).getOrElse {
            Log.e(TAG, "Hand detection failed", it)
            hasFailed = true
            emptyList()
        }
        _hands.value = tracker.update(observations, image.width / image.height.toFloat(), viewAspect, time)
    }

    @Synchronized
    fun close() {
        isClosed = true
        detector.close()
    }

    private companion object {
        const val TAG = "HandTrackingSession"
        const val MAX_IMAGE_SIDE = 512
    }
}
