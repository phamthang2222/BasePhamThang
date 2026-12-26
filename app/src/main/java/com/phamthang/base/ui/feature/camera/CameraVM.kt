package com.phamthang.base.ui.feature.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.data.video.VideoStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class CameraVM @Inject constructor(
    private val videoStore: VideoStore
) : ViewModel() {

    private val _uiState = MutableStateFlow<CameraUiState>(CameraUiState.Idle)
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private var timer: Job? = null

    fun newVideoFile(): Result<File> = videoStore.newVideoFile()

    fun onRecordingStarted() {
        timer?.cancel()
        timer = viewModelScope.launch {
            var seconds = 0
            while (true) {
                _uiState.value = CameraUiState.Recording(seconds++)
                delay(ONE_SECOND)
            }
        }
    }

    fun onRecordingStopping() {
        timer?.cancel()
        _uiState.value = CameraUiState.Saving
    }

    fun onRecordingFinished() {
        timer?.cancel()
        _uiState.value = CameraUiState.Idle
    }

    private companion object {
        const val ONE_SECOND = 1_000L
    }
}
