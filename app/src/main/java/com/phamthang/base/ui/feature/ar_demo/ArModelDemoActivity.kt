package com.phamthang.base.ui.feature.ar_demo

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.filament.IndirectLight
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.HitResult
import com.google.ar.core.Plane
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityArModelDemoBinding
import dagger.hilt.android.AndroidEntryPoint
import io.github.sceneview.SceneView
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.ar.node.AnchorNode
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.node.ModelNode
import kotlinx.coroutines.launch

/**
 * Demo Activity demonstrating 3D model movement & animation control on real-world AR planes
 * using SceneView (ARCore + Filament) + Kotlin + XML + MVVM.
 *
 * Automatically requests Google Play Services for AR installation via [ArCoreApk.requestInstall]
 * on compatible devices, and seamlessly falls back to CameraX + transparent [SceneView] on
 * devices without ARCore support.
 */
@AndroidEntryPoint
class ArModelDemoActivity : BaseActivity<ArModelControlViewModel, ActivityArModelDemoBinding>() {

    private enum class RenderMode { NONE, ARCORE, FALLBACK_CAMERAX }

    private var activeMode: RenderMode = RenderMode.NONE
    private var userRequestedArInstall: Boolean = true

    // ARCore mode views & nodes
    private var arSceneView: ARSceneView? = null
    private var anchorNode: AnchorNode? = null
    private var anchorWorldY: Float = 0f

    // Fallback mode views
    private var fallbackSceneView: SceneView? = null

    // Shared 3D model state
    private var modelNode: ModelNode? = null
    private var lastFrameTimestampNs: Long = 0L
    private var currentPlayingAnimState: ArModelMovementController.AnimationState? = null
    private var isPlacingModel: Boolean = false

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            checkAndInitializeRenderMode()
        } else {
            viewModel.onCameraPermissionDenied()
        }
    }

    override fun createViewModel(): Class<ArModelControlViewModel> =
        ArModelControlViewModel::class.java

    override fun getViewDataBinding(): ActivityArModelDemoBinding =
        ActivityArModelDemoBinding.inflate(layoutInflater)

    override fun shouldAllowBackWithoutId(): Boolean = true

    override fun initView() {
        setupControls()
    }

    override fun onResume() {
        super.onResume()
        if (activeMode == RenderMode.NONE) {
            ensureCameraPermissionAndStart()
        }
    }

    override fun bindViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderUiState(state)
                }
            }
        }
    }

    private fun setupControls() {
        binding.joystickView.setOnJoystickMoveListener { x, y, strength ->
            viewModel.onJoystickInput(x, y, strength)
        }

        binding.btnJump.setOnClickListener {
            viewModel.onJumpClicked()
        }

        binding.btnReset.setOnClickListener {
            when (activeMode) {
                RenderMode.ARCORE -> {
                    clearPlacedArModel()
                    viewModel.onModelReset()
                }

                RenderMode.FALLBACK_CAMERAX -> {
                    viewModel.onFallbackReady(
                        initialX = FALLBACK_INITIAL_X,
                        initialY = FALLBACK_INITIAL_Y,
                        initialZ = FALLBACK_INITIAL_Z
                    )
                    modelNode?.let { node ->
                        node.position = Position(FALLBACK_INITIAL_X, FALLBACK_INITIAL_Y, FALLBACK_INITIAL_Z)
                        node.rotation = Rotation(0f, 0f, 0f)
                        updateModelAnimation(node, ArModelMovementController.AnimationState.IDLE)
                    }
                }

                RenderMode.NONE -> Unit
            }
        }

        binding.btnTerrainFollow.setOnClickListener {
            viewModel.toggleTerrainFollow()
        }
    }

    private fun ensureCameraPermissionAndStart() {
        val hasCamera = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCamera) {
            checkAndInitializeRenderMode()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    /**
     * Checks ARCore availability asynchronously and invokes [ArCoreApk.requestInstall] when
     * supported. Falls back to CameraX + transparent [SceneView] if unsupported or declined.
     */
    private fun checkAndInitializeRenderMode() {
        ArCoreApk.getInstance().checkAvailabilityAsync(this) { availability ->
            if (isFinishing || isDestroyed || activeMode != RenderMode.NONE) return@checkAvailabilityAsync

            if (!availability.isSupported) {
                startFallbackMode()
                return@checkAvailabilityAsync
            }

            try {
                when (ArCoreApk.getInstance().requestInstall(this, userRequestedArInstall)) {
                    ArCoreApk.InstallStatus.INSTALLED -> {
                        startArCoreMode()
                    }

                    ArCoreApk.InstallStatus.INSTALL_REQUESTED -> {
                        // Play Store prompt is shown; onResume() will re-check once user returns.
                        userRequestedArInstall = false
                        viewModel.onRequestingArInstall()
                    }
                }
            } catch (_: UnavailableUserDeclinedInstallationException) {
                startFallbackMode()
            } catch (_: UnavailableDeviceNotCompatibleException) {
                startFallbackMode()
            } catch (_: Exception) {
                startFallbackMode()
            }
        }
    }

    // region ARCore Mode

    private fun startArCoreMode() {
        if (activeMode != RenderMode.NONE) return
        activeMode = RenderMode.ARCORE

        binding.cameraPreviewView.visibility = View.GONE
        binding.sceneContainer.removeAllViews()

        val sceneView = ARSceneView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            lifecycle = this@ArModelDemoActivity.lifecycle
            planeRenderer.isEnabled = true

            // Disable ENVIRONMENTAL_HDR estimator which frequently returns dark/zero IBL on many ARCore devices
            lightEstimator = null
            indirectLight = IndirectLight.Builder()
                .irradiance(1, floatArrayOf(1f, 1f, 1f))
                .intensity(35_000f)
                .build(engine)
            mainLightNode?.intensity = 100_000f

            configureSession { session, config ->
                config.planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
                config.lightEstimationMode = Config.LightEstimationMode.AMBIENT_INTENSITY
                config.depthMode = if (session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) {
                    Config.DepthMode.AUTOMATIC
                } else {
                    Config.DepthMode.DISABLED
                }
            }

            onSessionUpdated = { _, frame ->
                handleArSessionFrame(frame)
            }

            onGestureListener =
                object : io.github.sceneview.gesture.GestureDetector.SimpleOnGestureListener() {
                    override fun onSingleTapConfirmed(
                        e: MotionEvent,
                        node: io.github.sceneview.node.Node?
                    ) {
                        if (modelNode == null && !isPlacingModel) {
                            placeModelAtTap(e)
                        }
                    }
                }
        }

        arSceneView = sceneView
        binding.sceneContainer.addView(sceneView)
    }

    private fun handleArSessionFrame(frame: Frame) {
        if (modelNode == null) {
            val hasPlane = frame.getUpdatedTrackables(Plane::class.java).any { plane ->
                plane.trackingState == TrackingState.TRACKING &&
                    plane.type == Plane.Type.HORIZONTAL_UPWARD_FACING
            }
            if (hasPlane) {
                viewModel.onPlaneDetected()
            }
        }

        val activeModel = modelNode ?: return
        val timestampNs = frame.timestamp
        if (lastFrameTimestampNs == 0L) {
            lastFrameTimestampNs = timestampNs
            return
        }
        val deltaTimeSeconds = ((timestampNs - lastFrameTimestampNs) / 1_000_000_000.0).toFloat()
        lastFrameTimestampNs = timestampNs

        val zAxis = frame.camera.pose.zAxis
        val cameraForwardX = -zAxis[0]
        val cameraForwardZ = -zAxis[2]

        val targetLocalGroundY = if (viewModel.uiState.value.isTerrainFollowEnabled) {
            sampleTerrainHeightOffset(frame, activeModel)
        } else {
            null
        }

        val transform = viewModel.onFrameUpdate(
            deltaTimeSeconds = deltaTimeSeconds,
            cameraForwardX = cameraForwardX,
            cameraForwardZ = cameraForwardZ,
            targetGroundY = targetLocalGroundY
        )

        activeModel.position = Position(transform.x, transform.y, transform.z)
        activeModel.rotation = Rotation(x = 0f, y = transform.yawDegrees, z = 0f)
        updateModelAnimation(activeModel, transform.animationState)
    }

    private fun sampleTerrainHeightOffset(frame: Frame, node: ModelNode): Float? {
        val anchor = anchorNode?.anchor ?: return null
        val anchorPose = anchor.pose
        val worldX = anchorPose.tx() + node.position.x
        val worldZ = anchorPose.tz() + node.position.z

        var bestPlaneY: Float? = null
        var bestVerticalDist = Float.MAX_VALUE
        val currentWorldY = anchorWorldY + node.position.y

        for (plane in frame.getUpdatedTrackables(Plane::class.java)) {
            if (plane.trackingState != TrackingState.TRACKING) continue
            if (plane.type != Plane.Type.HORIZONTAL_UPWARD_FACING) continue

            val planePose = plane.centerPose
            val dx = worldX - planePose.tx()
            val dz = worldZ - planePose.tz()
            val withinBounds = kotlin.math.abs(dx) <= plane.extentX * 0.5f &&
                kotlin.math.abs(dz) <= plane.extentZ * 0.5f

            if (withinBounds) {
                val verticalDist = kotlin.math.abs(planePose.ty() - currentWorldY)
                if (verticalDist < bestVerticalDist) {
                    bestVerticalDist = verticalDist
                    bestPlaneY = planePose.ty()
                }
            }
        }

        return bestPlaneY?.let { it - anchorWorldY }
    }

    private fun placeModelAtTap(event: MotionEvent) {
        val currentArView = arSceneView ?: return
        val frame = currentArView.frame ?: return

        val hitResult: HitResult = frame.hitTest(event.x, event.y).firstOrNull { hit ->
            val trackable = hit.trackable
            trackable is Plane &&
                trackable.trackingState == TrackingState.TRACKING &&
                trackable.isPoseInPolygon(hit.hitPose)
        } ?: return

        isPlacingModel = true
        viewModel.onModelLoading()

        val anchor = hitResult.createAnchor()
        anchorWorldY = hitResult.hitPose.ty()

        lifecycleScope.launch {
            try {
                val modelInstance = currentArView.modelLoader.loadModelInstance(MODEL_ASSET_PATH)
                if (modelInstance == null) {
                    anchor.detach()
                    isPlacingModel = false
                    viewModel.onError(getString(R.string.ar_demo_status_model_error))
                    return@launch
                }

                val newAnchorNode = AnchorNode(
                    engine = currentArView.engine,
                    anchor = anchor
                )

                val newModelNode = ModelNode(
                    modelInstance = modelInstance,
                    scaleToUnits = MODEL_SCALE_METERS,
                    autoAnimate = false
                ).apply {
                    isEditable = false
                    position = Position(0f, 0f, 0f)
                }

                newAnchorNode.addChildNode(newModelNode)
                currentArView.addChildNode(newAnchorNode)

                anchorNode = newAnchorNode
                modelNode = newModelNode
                lastFrameTimestampNs = 0L
                currentPlayingAnimState = null
                isPlacingModel = false

                updateModelAnimation(newModelNode, ArModelMovementController.AnimationState.IDLE)
                viewModel.onModelPlaced()
            } catch (e: Exception) {
                anchor.detach()
                isPlacingModel = false
                viewModel.onError(e.localizedMessage ?: getString(R.string.ar_demo_status_model_error))
            }
        }
    }

    private fun clearPlacedArModel() {
        anchorNode?.let { existingAnchor ->
            arSceneView?.removeChildNode(existingAnchor)
            existingAnchor.destroy()
        }
        anchorNode = null
        modelNode = null
        lastFrameTimestampNs = 0L
        currentPlayingAnimState = null
        isPlacingModel = false
    }

    // endregion

    // region Fallback Mode (CameraX + Transparent SceneView)

    private fun startFallbackMode() {
        if (activeMode != RenderMode.NONE) return
        activeMode = RenderMode.FALLBACK_CAMERAX

        viewModel.onModelLoading()
        binding.cameraPreviewView.visibility = View.VISIBLE
        startCameraXPreview()

        binding.sceneContainer.removeAllViews()
        val sceneView = SceneView(
            context = this,
            isOpaque = false
        ).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            lifecycle = this@ArModelDemoActivity.lifecycle

            // Transparent SurfaceView overlay directly above CameraX PreviewView's SurfaceView
            setZOrderMediaOverlay(true)
            holder.setFormat(PixelFormat.TRANSLUCENT)
            setBackgroundColor(Color.TRANSPARENT)
            view.blendMode = com.google.android.filament.View.BlendMode.TRANSLUCENT
            skybox = null
            scene.skybox = null
            indirectLight = IndirectLight.Builder()
                .irradiance(1, floatArrayOf(1f, 1f, 1f))
                .intensity(35_000f)
                .build(engine)
            mainLightNode?.intensity = 100_000f
            renderer.clearOptions = renderer.clearOptions.apply {
                clear = true
                clearColor = floatArrayOf(0f, 0f, 0f, 0f)
            }

            cameraNode.position = Position(0f, 0.25f, 0.6f)
            cameraNode.lookAt(Position(FALLBACK_INITIAL_X, FALLBACK_INITIAL_Y + 0.25f, FALLBACK_INITIAL_Z))

            onFrame = { frameTimeNanos ->
                handleFallbackFrame(frameTimeNanos)
            }
        }

        fallbackSceneView = sceneView
        binding.sceneContainer.addView(sceneView)

        lifecycleScope.launch {
            try {
                val modelInstance = sceneView.modelLoader.loadModelInstance(MODEL_ASSET_PATH)
                if (modelInstance == null) {
                    viewModel.onError(getString(R.string.ar_demo_status_model_error))
                    return@launch
                }

                val newModelNode = ModelNode(
                    modelInstance = modelInstance,
                    scaleToUnits = 0.75f,
                    autoAnimate = false
                ).apply {
                    isEditable = false
                    position = Position(FALLBACK_INITIAL_X, FALLBACK_INITIAL_Y, FALLBACK_INITIAL_Z)
                }

                sceneView.addChildNode(newModelNode)
                modelNode = newModelNode
                lastFrameTimestampNs = 0L
                currentPlayingAnimState = null

                updateModelAnimation(newModelNode, ArModelMovementController.AnimationState.IDLE)
                viewModel.onFallbackReady(
                    initialX = FALLBACK_INITIAL_X,
                    initialY = FALLBACK_INITIAL_Y,
                    initialZ = FALLBACK_INITIAL_Z
                )
            } catch (e: Exception) {
                viewModel.onError(e.localizedMessage ?: getString(R.string.ar_demo_status_model_error))
            }
        }
    }

    private fun startCameraXPreview() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener(
            {
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = binding.cameraPreviewView.surfaceProvider
                    }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        this,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview
                    )
                } catch (_: Exception) {
                    // Camera preview unavailable (e.g. emulator without camera); 3D scene still works.
                }
            },
            ContextCompat.getMainExecutor(this)
        )
    }

    private fun handleFallbackFrame(frameTimeNanos: Long) {
        val activeModel = modelNode ?: return
        if (lastFrameTimestampNs == 0L) {
            lastFrameTimestampNs = frameTimeNanos
            return
        }
        val deltaTimeSeconds = ((frameTimeNanos - lastFrameTimestampNs) / 1_000_000_000.0).toFloat()
        lastFrameTimestampNs = frameTimeNanos

        val transform = viewModel.onFrameUpdate(
            deltaTimeSeconds = deltaTimeSeconds,
            cameraForwardX = 0f,
            cameraForwardZ = -1f,
            targetGroundY = null
        )

        activeModel.position = Position(transform.x, transform.y, transform.z)
        activeModel.rotation = Rotation(x = 0f, y = transform.yawDegrees, z = 0f)
        updateModelAnimation(activeModel, transform.animationState)
    }

    // endregion

    private fun updateModelAnimation(
        node: ModelNode,
        state: ArModelMovementController.AnimationState
    ) {
        if (currentPlayingAnimState == state) return
        currentPlayingAnimState = state

        val animationCount = node.animator.animationCount
        if (animationCount <= 0) return

        val preferredKeywords = when (state) {
            ArModelMovementController.AnimationState.IDLE -> listOf("idle", "stand", "breath")
            ArModelMovementController.AnimationState.WALK -> listOf("walk", "walking")
            ArModelMovementController.AnimationState.RUN -> listOf("run", "running", "sprint")
            ArModelMovementController.AnimationState.JUMP -> listOf("jump", "hop")
        }

        val matchedIndex = (0 until animationCount).firstOrNull { index ->
            val animName = node.animator.getAnimationName(index).lowercase()
            preferredKeywords.any { keyword -> animName.contains(keyword) }
        } ?: 0

        val loop = state != ArModelMovementController.AnimationState.JUMP
        node.stopAnimation(matchedIndex)
        node.playAnimation(animationIndex = matchedIndex, loop = loop)
    }

    private fun renderUiState(state: ArModelControlUiState) {
        val statusText = when (val status = state.status) {
            is ArTrackingStatus.RequestingArInstall -> getString(R.string.ar_demo_status_requesting_install)
            is ArTrackingStatus.ScanningPlane -> getString(R.string.ar_demo_status_scanning)
            is ArTrackingStatus.ReadyToPlace -> getString(R.string.ar_demo_status_tap_to_place)
            is ArTrackingStatus.LoadingModel -> getString(R.string.ar_demo_status_loading_model)
            is ArTrackingStatus.ModelPlaced -> getString(R.string.ar_demo_status_ready)
            is ArTrackingStatus.FallbackReady -> getString(R.string.ar_demo_status_fallback_ready)
            is ArTrackingStatus.ArUnsupported -> getString(R.string.ar_demo_status_unsupported)
            is ArTrackingStatus.CameraPermissionDenied -> getString(R.string.ar_demo_status_camera_denied)
            is ArTrackingStatus.Error -> status.message
        }
        binding.tvStatus.text = statusText

        val isControllable = state.status is ArTrackingStatus.ModelPlaced ||
            state.status is ArTrackingStatus.FallbackReady
        val controlsVisibility = if (isControllable) View.VISIBLE else View.GONE
        binding.joystickView.visibility = controlsVisibility
        binding.layoutActions.visibility = controlsVisibility
        binding.tvAnimState.visibility = controlsVisibility

        // Hide terrain-follow toggle in fallback mode (no ARCore planes)
        binding.btnTerrainFollow.visibility = if (state.isFallbackMode) View.GONE else View.VISIBLE

        binding.tvAnimState.text = when (state.animationState) {
            ArModelMovementController.AnimationState.IDLE -> getString(R.string.ar_demo_state_idle)
            ArModelMovementController.AnimationState.WALK -> getString(R.string.ar_demo_state_walk)
            ArModelMovementController.AnimationState.RUN -> getString(R.string.ar_demo_state_run)
            ArModelMovementController.AnimationState.JUMP -> getString(R.string.ar_demo_state_jump)
        }

        binding.btnTerrainFollow.text = if (state.isTerrainFollowEnabled) {
            getString(R.string.ar_demo_btn_terrain_on)
        } else {
            getString(R.string.ar_demo_btn_terrain_off)
        }
    }

    override fun onDestroy() {
        clearPlacedArModel()
        fallbackSceneView = null
        arSceneView = null
        super.onDestroy()
    }

    companion object {
        private const val MODEL_ASSET_PATH = "models/robot_expressive.glb"
        private const val MODEL_SCALE_METERS = 0.45f
        private const val FALLBACK_INITIAL_X = 0f
        private const val FALLBACK_INITIAL_Y = -0.55f
        private const val FALLBACK_INITIAL_Z = -2.0f
    }
}
