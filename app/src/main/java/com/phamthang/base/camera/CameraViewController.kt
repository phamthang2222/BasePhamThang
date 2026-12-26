package com.phamthang.base.camera

import android.graphics.ImageFormat
import androidx.lifecycle.LifecycleOwner
import com.otaliastudios.cameraview.CameraException
import com.otaliastudios.cameraview.CameraListener
import com.otaliastudios.cameraview.CameraOptions
import com.otaliastudios.cameraview.CameraView
import com.otaliastudios.cameraview.VideoResult
import com.otaliastudios.cameraview.controls.Audio
import com.otaliastudios.cameraview.controls.Facing
import com.otaliastudios.cameraview.filter.Filter
import com.otaliastudios.cameraview.size.AspectRatio
import com.otaliastudios.cameraview.size.SizeSelectors
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File

/** [CameraController] on top of natario1's CameraView. */
class CameraViewController(
    private val cameraView: CameraView,
    effectFilter: Filter
) : CameraController {

    private val _events = MutableSharedFlow<CameraEvent>(extraBufferCapacity = EVENT_BUFFER)
    override val events: SharedFlow<CameraEvent> = _events.asSharedFlow()

    private val listener = object : CameraListener() {
        override fun onCameraOpened(options: CameraOptions) {
            _events.tryEmit(CameraEvent.Opened)
        }

        override fun onVideoRecordingStart() {
            _events.tryEmit(CameraEvent.RecordingStarted)
        }

        override fun onVideoTaken(result: VideoResult) {
            _events.tryEmit(CameraEvent.RecordingSaved(result.file))
        }

        override fun onCameraError(exception: CameraException) {
            _events.tryEmit(CameraEvent.Failed(exception))
        }
    }

    init {
        cameraView.addCameraListener(listener)
        cameraView.filter = effectFilter
        cameraView.setPreviewStreamSize(
            SizeSelectors.or(
                SizeSelectors.and(
                    SizeSelectors.aspectRatio(AspectRatio.of(9, 16), 0f),
                    SizeSelectors.maxWidth(MAX_STREAM_WIDTH),
                    SizeSelectors.biggest()
                ),
                SizeSelectors.and(SizeSelectors.maxWidth(MAX_STREAM_WIDTH), SizeSelectors.biggest()),
                SizeSelectors.biggest()
            )
        )
    }

    override fun start(owner: LifecycleOwner, withAudio: Boolean) {
        // CameraView refuses to open when audio is on and the microphone permission is missing.
        cameraView.audio = if (withAudio) Audio.ON else Audio.OFF
        cameraView.setLifecycleOwner(owner)
    }

    override fun setFrameListener(listener: (CameraFrame) -> Unit) {
        cameraView.clearFrameProcessors()
        cameraView.addFrameProcessor { frame ->
            if (frame.format == ImageFormat.NV21) {
                listener(
                    CameraFrame(
                        data = frame.getData(),
                        width = frame.size.width,
                        height = frame.size.height,
                        rotation = frame.rotationToView,
                        isMirrored = cameraView.facing == Facing.FRONT
                    )
                )
            }
        }
    }

    override fun switchLens() {
        if (!cameraView.isTakingVideo) cameraView.toggleFacing()
    }

    override fun startRecording(output: File) {
        if (!cameraView.isTakingVideo) cameraView.takeVideoSnapshot(output)
    }

    override fun stopRecording() {
        if (cameraView.isTakingVideo) cameraView.stopVideo()
    }

    private companion object {
        const val EVENT_BUFFER = 8
        const val MAX_STREAM_WIDTH = 720
    }
}
