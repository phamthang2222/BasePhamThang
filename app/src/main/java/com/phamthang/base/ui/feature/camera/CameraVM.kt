package com.phamthang.base.ui.feature.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.camera.CameraFrame
import com.phamthang.base.data.video.VideoStore
import com.phamthang.base.domain.effect.EffectChoiceRepository
import com.phamthang.base.domain.hand.HandGesture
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
    private val choiceRepository: EffectChoiceRepository,
    private val handTracking: HandTrackingSession
) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    /** The hand in the newest camera frame. Separate from [uiState], as it changes every frame. */
    val hand: StateFlow<HandPose?> = handTracking.hand

    private var timer: Job? = null

    init {
        viewModelScope.launch {
            choiceRepository.load().onSuccess { choice -> _uiState.update { it.copy(choice = choice) } }
        }
    }

    /** Called on the camera's frame thread. */
    fun onCameraFrame(frame: CameraFrame, viewAspect: Float) = handTracking.onFrame(frame, viewAspect)

    fun onEffectSlotClick(gesture: HandGesture) {
        _uiState.update { it.copy(choice = it.choice.next(gesture)) }
        val choice = _uiState.value.choice
        // If this fails, the choice still holds until the app is closed.
        viewModelScope.launch { choiceRepository.save(choice) }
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
