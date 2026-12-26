package com.phamthang.base.ui.feature.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.camera.CameraFrame
import com.phamthang.base.data.video.VideoStore
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectRepository
import com.phamthang.base.domain.hand.HandPose
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class CameraVM @Inject constructor(
    private val videoStore: VideoStore,
    private val effectRepository: EffectRepository,
    private val handTracking: HandTrackingSession
) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    /** The hands in the newest camera frame. Separate from [uiState], as they change every frame. */
    val hands: StateFlow<List<HandPose?>> = handTracking.hands

    private var timer: Job? = null

    init {
        viewModelScope.launch {
            effectRepository.loadChosen().onSuccess { effect ->
                if (effect != null) _uiState.update { it.copy(chosenEffect = effect) }
            }
        }
    }

    /** Called on the camera's frame thread. */
    fun onCameraFrame(frame: CameraFrame, viewAspect: Float) = handTracking.onFrame(frame, viewAspect)

    fun onEffectClick(effect: Effect) {
        _uiState.update { it.copy(chosenEffect = effect) }
        // If this fails, the choice still holds until the screen is closed.
        viewModelScope.launch { effectRepository.saveChosen(effect) }
    }

    fun newVideoFile(): Result<File> = videoStore.newVideoFile()

    fun onRecordingStarted() {
        timer?.cancel()
        timer = viewModelScope.launch {
            var seconds = 0
            while (true) {
                show(RecordingState.Recording(seconds++))
                delay(ONE_SECOND)
            }
        }
    }

    fun onRecordingStopping() {
        timer?.cancel()
        show(RecordingState.Saving)
    }

    fun onRecordingFinished() {
        timer?.cancel()
        show(RecordingState.Idle)
    }

    private fun show(recording: RecordingState) = _uiState.update { it.copy(recording = recording) }

    override fun onCleared() {
        handTracking.close()
        super.onCleared()
    }

    private companion object {
        const val ONE_SECOND = 1_000L
    }
}
