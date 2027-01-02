package com.phamthang.base.presentation.default_ui.permission

import android.Manifest
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.vifarmer.ads.lib.Utils.EventTrackingHelper
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import com.phamthang.base.core.ads.AdsHelper
import com.phamthang.base.core.ads.NativeType
import com.phamthang.base.core.base.BaseBindingActivity
import com.phamthang.base.databinding.ActivityPermissionBinding
import com.phamthang.base.core.ui.dialog.DialogPer
import com.phamthang.base.core.extension.gone
import com.phamthang.base.core.extension.isTiRaMiSu
import com.phamthang.base.core.extension.openAppPermissionSettings
import com.phamthang.base.core.extension.tap
import com.phamthang.base.core.extension.visible
import com.phamthang.base.presentation.home.HomeActivity
import com.phamthang.base.core.util.Constants
import com.phamthang.base.core.util.PermissionManager
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class PermissionActivity : BaseBindingActivity<ActivityPermissionBinding>() {

    private lateinit var perCameraLauncher: ActivityResultLauncher<String>
    private lateinit var perStorageLauncher: ActivityResultLauncher<String>

    override fun inflateBinding(): ActivityPermissionBinding =
        ActivityPermissionBinding.inflate(layoutInflater)

    override fun initView() {
        EventTrackingHelper.logEvent(this, Constants.TrackingKeys.permission_open)

        perCameraLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            binding.swCamera.isChecked = isGranted
            binding.swCamera.isEnabled = !isGranted
            if (!isGranted && !PermissionManager.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)) {
                showPermissionSettingsDialog()
            }
        }

        perStorageLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            binding.swStorage.isChecked = isGranted
            binding.swStorage.isEnabled = !isGranted
            if (!isGranted && !PermissionManager.shouldShowRequestPermissionRationale(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                showPermissionSettingsDialog()
            }
        }

        updatePermissionSwitchStates()

        binding.swStorage.setOnCheckedChangeListener { button, isChecked ->
            if (button.isPressed && isChecked) {
                handlePermissionRequest(Manifest.permission.WRITE_EXTERNAL_STORAGE, perStorageLauncher)
                EventTrackingHelper.logEventWithAParam(this, Constants.TrackingKeys.permission_allow_click, "per_name", "STORAGE")
                AppOpenManager.getInstance().disableAppResumeWithActivity(PermissionActivity::class.java)
            } else if (button.isPressed && !isChecked) {
                binding.swStorage.isChecked = true
            }
        }

        binding.swCamera.setOnCheckedChangeListener { button, isChecked ->
            if (button.isPressed && isChecked) {
                handlePermissionRequest(Manifest.permission.CAMERA, perCameraLauncher)
                EventTrackingHelper.logEventWithAParam(this, Constants.TrackingKeys.permission_allow_click, "per_name", "CAMERA")
                AppOpenManager.getInstance().disableAppResumeWithActivity(PermissionActivity::class.java)
            } else if (button.isPressed && !isChecked) {
                binding.swCamera.isChecked = true
            }
        }

        binding.tvContinue.tap {
            EventTrackingHelper.logEvent(this, Constants.TrackingKeys.permission_continue_click)
            showActivity(HomeActivity::class.java, null)
            finishAffinity()
        }

        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            binding.rlWriteStorage.visible()
        }else{
            binding.rlWriteStorage.gone()
        }

        loadAds()
    }

    private fun handlePermissionRequest(permission: String, launcher: ActivityResultLauncher<String>) {
        when {
            PermissionManager.hasPermission(permission, this) -> {

            }
            PermissionManager.shouldShowRequestPermissionRationale(this, permission) -> {
                showPermissionSettingsDialog()
            }
            else -> {
                PermissionManager.requestAPermission(this, permission, launcher)
            }
        }
    }

    private fun showPermissionSettingsDialog() {
        val dialog = DialogPer {
            openAppPermissionSettings()
        }
        dialog.show(supportFragmentManager, "dialog_permission_settings")
    }

    override fun onResume() {
        super.onResume()
        updatePermissionSwitchStates()
        AppOpenManager.getInstance().enableAppResumeWithActivity(PermissionActivity::class.java)
    }

    private fun updatePermissionSwitchStates() {
        val isStorageGranted = PermissionManager.hasPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE, this)
        binding.swStorage.isChecked = isStorageGranted
        binding.swStorage.isEnabled = !isStorageGranted

        val isCameraGranted = PermissionManager.hasPermission(Manifest.permission.CAMERA, this)
        binding.swCamera.isChecked = isCameraGranted
        binding.swCamera.isEnabled = !isCameraGranted
    }

    private fun loadAds(){
        AdsHelper.loadNative(
            activity = this,
            lifecycleOwner = this,
            frAds = binding.frAds,
            remoteKeyMain = Constants.RemoteKeys.native_per,
            type = NativeType.NATIVE_LARGE_ABOVE,
            isCtaAnimated = true
        )
    }

}
