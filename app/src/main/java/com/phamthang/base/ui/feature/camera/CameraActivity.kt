package com.phamthang.base.ui.feature.camera

import android.Manifest
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.camera.CameraController
import com.phamthang.base.camera.CameraEvent
import com.phamthang.base.camera.CameraViewController
import com.phamthang.base.databinding.ActivityCameraBinding
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.visibleOrGone
import com.phamthang.base.render.EffectLayer
import com.phamthang.base.render.EffectOverlayFilter
import com.phamthang.base.render.FilamentStage
import com.phamthang.base.ui.feature.player.PlayerActivity
import com.phamthang.base.utils.PermissionManager
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CameraActivity : BaseActivity<CameraVM, ActivityCameraBinding>() {

    private lateinit var stage: FilamentStage
    private lateinit var camera: CameraController
    private val effectAdapter = EffectAdapter { viewModel.onEffectClick(it) }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            startCamera()
        }

    override fun createViewModel(): Class<CameraVM> = CameraVM::class.java

    override fun getViewDataBinding(): ActivityCameraBinding =
        ActivityCameraBinding.inflate(layoutInflater)

    override fun initView() {
        stage = FilamentStage(assets)
        camera = CameraViewController(
            cameraView = binding.cameraView,
            effectFilter = EffectOverlayFilter(EffectLayer(stage))
        )
        camera.setFrameListener { frame ->
            val view = binding.cameraView
            if (view.width > 0 && view.height > 0) {
                viewModel.onCameraFrame(frame, view.width / view.height.toFloat())
            }
        }
        binding.rvEffects.adapter = effectAdapter
        binding.btnRecord.tap { onRecordClick() }
        binding.btnSwitchCamera.tap { camera.switchLens() }

        val required = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (required.all { PermissionManager.hasPermission(it, this) }) {
            startCamera()
        } else {
            permissionLauncher.launch(required)
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState, action = ::render)
        collectLifecycleFlow(viewModel.hands) { hands ->
            stage.hands = hands
            showGestures(hands.mapNotNull { it?.gesture })
        }
        // CREATED, so a recording that ends because the app went to the background is not missed.
        collectLifecycleFlow(camera.events, Lifecycle.State.CREATED, ::onCameraEvent)
    }

    /** The effect camera works offline, so losing the connection must not cover it. */
    override fun onNetworkChanged(isConnected: Boolean) = Unit

    private fun startCamera() {
        if (!PermissionManager.hasPermission(Manifest.permission.CAMERA, this)) {
            toast(R.string.camera_permission_needed)
            finish()
            return
        }
        val withAudio = PermissionManager.hasPermission(Manifest.permission.RECORD_AUDIO, this)
        if (!withAudio) toast(R.string.recording_without_sound)
        camera.start(this, withAudio)
    }

    private fun onRecordClick() {
        when (viewModel.uiState.value.recording) {
            RecordingState.Idle -> viewModel.newVideoFile()
                .onSuccess(camera::startRecording)
                .onFailure(::showFailure)

            is RecordingState.Recording -> {
                viewModel.onRecordingStopping()
                camera.stopRecording()
            }

            RecordingState.Saving -> Unit
        }
    }

    private fun onCameraEvent(event: CameraEvent) {
        when (event) {
            CameraEvent.Opened -> Unit
            CameraEvent.RecordingStarted -> viewModel.onRecordingStarted()
            is CameraEvent.RecordingSaved -> {
                viewModel.onRecordingFinished()
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    startActivity(PlayerActivity.newIntent(this, event.file))
                }
            }

            is CameraEvent.Failed -> {
                viewModel.onRecordingFinished()
                showFailure(event.cause)
            }
        }
    }

    private fun render(state: CameraUiState) {
        stage.effect = state.chosenEffect
        effectAdapter.submitList(state.effects.map { EffectItem(it, isChosen = it == state.chosenEffect) })
        val recording = state.recording as? RecordingState.Recording
        binding.tvRecordingTime.visibleOrGone(recording != null)
        recording?.let {
            binding.tvRecordingTime.text =
                getString(R.string.recording_time, it.seconds / 60, it.seconds % 60)
        }
        binding.btnRecord.isEnabled = state.recording != RecordingState.Saving
        binding.btnRecord.setImageResource(
            if (recording != null) R.drawable.ic_record_stop else R.drawable.ic_record_start
        )
        binding.btnRecord.contentDescription =
            getString(if (recording != null) R.string.stop_recording else R.string.start_recording)
        binding.btnSwitchCamera.visibleOrGone(state.recording == RecordingState.Idle)
    }

    /** Lights up the gestures that the camera sees, one for each hand. */
    private fun showGestures(gestures: List<HandGesture>) = with(binding.gestureHint) {
        tvOneFinger.isSelected = HandGesture.ONE_FINGER in gestures
        tvTwoFingers.isSelected = HandGesture.TWO_FINGERS in gestures
        tvOpenPalm.isSelected = HandGesture.OPEN_PALM in gestures
        tvFist.isSelected = HandGesture.FIST in gestures
    }

    private fun showFailure(cause: Throwable) {
        Log.e(TAG, "Camera failure", cause)
        toast(R.string.camera_failed)
    }

    private fun toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onDestroy() {
        if (::stage.isInitialized) stage.destroy()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "CameraActivity"
    }
}
