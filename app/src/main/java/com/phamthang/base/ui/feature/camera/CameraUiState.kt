package com.phamthang.base.ui.feature.camera

sealed interface CameraUiState {
    data object Idle : CameraUiState
    data class Recording(val seconds: Int) : CameraUiState

    /** Recording has stopped and the file is still being written. */
    data object Saving : CameraUiState
}
