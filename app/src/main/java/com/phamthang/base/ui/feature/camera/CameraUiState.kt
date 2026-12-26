package com.phamthang.base.ui.feature.camera

import com.phamthang.base.domain.effect.EffectChoice

data class CameraUiState(
    val recording: RecordingState = RecordingState.Idle,
    val choice: EffectChoice = EffectChoice.DEFAULT
)

sealed interface RecordingState {
    data object Idle : RecordingState
    data class Recording(val seconds: Int) : RecordingState

    /** Recording has stopped and the file is still being written. */
    data object Saving : RecordingState
}
