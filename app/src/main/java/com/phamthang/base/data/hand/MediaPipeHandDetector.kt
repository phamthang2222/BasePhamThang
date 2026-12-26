package com.phamthang.base.data.hand

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import com.phamthang.base.camera.UprightImage
import com.phamthang.base.domain.hand.HandObservation
import com.phamthang.base.domain.hand.HandPoint
import com.phamthang.base.domain.hand.Vec3
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class MediaPipeHandDetector @Inject constructor(
    @param:ApplicationContext private val context: Context
) : HandDetector {

    /** Follows one hand. Takes about half as long as [pairLandmarker] while there is only one. */
    private var singleLandmarker: HandLandmarker? = null
    private var pairLandmarker: HandLandmarker? = null
    private val search = SecondHandSearch()
    private var bitmap: Bitmap? = null
    private var lastTimeMillis = 0L

    override fun detect(image: UprightImage, timeMillis: Long): Result<List<HandObservation>> = runCatching {
        val landmarker = if (search.isDue(timeMillis)) {
            pairLandmarker ?: createLandmarker(hands = 2).also { pairLandmarker = it }
        } else {
            singleLandmarker ?: createLandmarker(hands = 1).also { singleLandmarker = it }
        }
        val bitmap = bitmap?.takeIf { it.width == image.width && it.height == image.height }
            ?: createBitmap(image.width, image.height).also { bitmap = it }
        bitmap.setPixels(image.pixels, 0, image.width, 0, 0, image.width, image.height)
        // MediaPipe fails unless the time of every frame is later than the one before.
        lastTimeMillis = maxOf(timeMillis, lastTimeMillis + 1)
        landmarker.detectForVideo(BitmapImageBuilder(bitmap).build(), lastTimeMillis).hands()
            .also { search.onResult(it.size, timeMillis) }
    }

    override fun close() {
        singleLandmarker?.close()
        singleLandmarker = null
        pairLandmarker?.close()
        pairLandmarker = null
        bitmap = null
    }

    /** Slow, because it loads the model. */
    private fun createLandmarker(hands: Int): HandLandmarker = HandLandmarker.createFromOptions(
        context,
        HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL_PATH).build())
            .setRunningMode(RunningMode.VIDEO)
            // While fewer hands than this are in view, it searches the whole image on every frame.
            .setNumHands(hands)
            .setMinHandDetectionConfidence(MIN_CONFIDENCE)
            .setMinHandPresenceConfidence(MIN_CONFIDENCE)
            .setMinTrackingConfidence(MIN_CONFIDENCE)
            .build()
    )

    // Not worldLandmarks(): with one side of the hand towards the camera, they come out so distorted
    // that an open hand looks closed.
    private fun HandLandmarkerResult.hands(): List<HandObservation> = landmarks()
        .filter { it.size >= HandPoint.COUNT }
        .map { points -> HandObservation(points.map { Vec3(it.x(), it.y(), it.z()) }) }

    private companion object {
        const val MODEL_PATH = "mediapipe/hand_landmarker.task"
        const val MIN_CONFIDENCE = 0.5f
    }
}
