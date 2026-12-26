package com.phamthang.base.camera

import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.SharedFlow
import java.io.File

/**
 * What the app needs from a camera. Screens talk to this interface only, so the camera library
 * behind it can be replaced without touching them.
 */
interface CameraController {

    val events: SharedFlow<CameraEvent>

    /** Opens and closes the camera with [owner]. Call it once the camera permission is granted. */
    fun start(owner: LifecycleOwner, withAudio: Boolean)

    /** Receives camera frames on a background thread. Frames are dropped while [listener] runs. */
    fun setFrameListener(listener: (CameraFrame) -> Unit)

    fun switchLens()

    /** Records the preview together with the effect drawn on top of it. */
    fun startRecording(output: File)

    fun stopRecording()
}

sealed interface CameraEvent {
    data object Opened : CameraEvent
    data object RecordingStarted : CameraEvent
    data class RecordingSaved(val file: File) : CameraEvent
    data class Failed(val cause: Throwable) : CameraEvent
}
