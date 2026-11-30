package com.phamthang.base.ui.feature.ar_demo

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

sealed interface ArTrackingStatus {
    data object RequestingArInstall : ArTrackingStatus
    data object ScanningPlane : ArTrackingStatus
    data object ReadyToPlace : ArTrackingStatus
    data object LoadingModel : ArTrackingStatus
    data object ModelPlaced : ArTrackingStatus
    data object FallbackReady : ArTrackingStatus
    data object ArUnsupported : ArTrackingStatus
    data object CameraPermissionDenied : ArTrackingStatus
    data class Error(val message: String) : ArTrackingStatus
}

data class ArModelControlUiState(
    val status: ArTrackingStatus = ArTrackingStatus.ScanningPlane,
    val animationState: ArModelMovementController.AnimationState = ArModelMovementController.AnimationState.IDLE,
    val isTerrainFollowEnabled: Boolean = true,
    val isFallbackMode: Boolean = false,
    val modelX: Float = 0f,
    val modelY: Float = 0f,
    val modelZ: Float = 0f
)

@HiltViewModel
class ArModelControlViewModel @Inject constructor() : ViewModel() {

    private val movementController = ArModelMovementController()

    private val _uiState = MutableStateFlow(ArModelControlUiState())
    val uiState: StateFlow<ArModelControlUiState> = _uiState.asStateFlow()

    @Volatile
    private var latestJoystick = ArModelMovementController.JoystickInput()

    fun onPlaneDetected() {
        _uiState.update { current ->
            if (current.status is ArTrackingStatus.ScanningPlane) {
                current.copy(status = ArTrackingStatus.ReadyToPlace)
            } else {
                current
            }
        }
    }

    fun onModelLoading() {
        _uiState.update { it.copy(status = ArTrackingStatus.LoadingModel) }
    }

    fun onModelPlaced(initialX: Float = 0f, initialY: Float = 0f, initialZ: Float = 0f) {
        val transform = movementController.reset(initialX, initialY, initialZ)
        latestJoystick = ArModelMovementController.JoystickInput()
        _uiState.update {
            it.copy(
                status = ArTrackingStatus.ModelPlaced,
                animationState = transform.animationState,
                modelX = transform.x,
                modelY = transform.y,
                modelZ = transform.z
            )
        }
    }

    fun onModelReset() {
        latestJoystick = ArModelMovementController.JoystickInput()
        movementController.reset()
        _uiState.update {
            it.copy(
                status = ArTrackingStatus.ReadyToPlace,
                animationState = ArModelMovementController.AnimationState.IDLE,
                modelX = 0f,
                modelY = 0f,
                modelZ = 0f
            )
        }
    }

    fun onRequestingArInstall() {
        _uiState.update { it.copy(status = ArTrackingStatus.RequestingArInstall) }
    }

    fun onFallbackReady(initialX: Float = 0f, initialY: Float = 0f, initialZ: Float = 0f) {
        val transform = movementController.reset(initialX, initialY, initialZ)
        latestJoystick = ArModelMovementController.JoystickInput()
        _uiState.update {
            it.copy(
                status = ArTrackingStatus.FallbackReady,
                isFallbackMode = true,
                isTerrainFollowEnabled = false,
                animationState = transform.animationState,
                modelX = transform.x,
                modelY = transform.y,
                modelZ = transform.z
            )
        }
    }

    fun onArUnsupported() {
        _uiState.update { it.copy(status = ArTrackingStatus.ArUnsupported) }
    }

    fun onCameraPermissionDenied() {
        _uiState.update { it.copy(status = ArTrackingStatus.CameraPermissionDenied) }
    }

    fun onError(message: String) {
        _uiState.update { it.copy(status = ArTrackingStatus.Error(message)) }
    }

    fun onJoystickInput(x: Float, y: Float, strength: Float) {
        latestJoystick = ArModelMovementController.JoystickInput(x, y, strength)
    }

    fun onJumpClicked() {
        movementController.triggerJump()
    }

    fun toggleTerrainFollow() {
        _uiState.update { it.copy(isTerrainFollowEnabled = !it.isTerrainFollowEnabled) }
    }

    /**
     * Called per AR frame (~60fps) from [io.github.sceneview.ar.ARSceneView.onSessionUpdated].
     * Returns the updated [ArModelMovementController.ModelTransform] for applying directly to the 3D Node.
     */
    fun onFrameUpdate(
        deltaTimeSeconds: Float,
        cameraForwardX: Float,
        cameraForwardZ: Float,
        targetGroundY: Float?
    ): ArModelMovementController.ModelTransform {
        val effectiveGroundY = if (_uiState.value.isTerrainFollowEnabled) targetGroundY else null
        val transform = movementController.step(
            deltaTimeSeconds = deltaTimeSeconds,
            input = latestJoystick,
            cameraForwardX = cameraForwardX,
            cameraForwardZ = cameraForwardZ,
            targetGroundY = effectiveGroundY
        )

        if (transform.animationState != _uiState.value.animationState) {
            _uiState.update {
                it.copy(
                    animationState = transform.animationState,
                    modelX = transform.x,
                    modelY = transform.y,
                    modelZ = transform.z
                )
            }
        }
        return transform
    }
}
