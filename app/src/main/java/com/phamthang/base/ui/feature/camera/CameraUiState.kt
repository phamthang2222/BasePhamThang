package com.phamthang.base.ui.feature.camera

import com.phamthang.base.domain.effect.Effect

data class CameraUiState(
    val recording: RecordingState = RecordingState.Idle,
    val effects: List<Effect> = Effect.entries,
    val chosenEffect: Effect = effects.first()
)

sealed interface RecordingState {
    data object Idle : RecordingState
    data class Recording(val seconds: Int) : RecordingState

    /** Recording has stopped and the file is still being written. */
    data object Saving : RecordingState
}
