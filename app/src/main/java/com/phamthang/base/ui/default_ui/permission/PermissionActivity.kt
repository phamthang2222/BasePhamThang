package com.phamthang.base.ui.default_ui.permission

import android.Manifest
import android.widget.CompoundButton
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.vifarmer.ads.lib.Utils.EventTrackingHelper
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import com.phamthang.base.ads.AdsHelper
import com.phamthang.base.ads.NativeType
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.base.CommonVM
import com.phamthang.base.databinding.ActivityPermissionBinding
import com.phamthang.base.dialog.DialogPer
import com.phamthang.base.extention.openAppPermissionSettings
import com.phamthang.base.extention.setupCtaZoomAnimation
import com.phamthang.base.extention.tap
import com.phamthang.base.ui.default_ui.wallpaper.SetWallpaperActivity
import com.phamthang.base.utils.Constants
import com.phamthang.base.utils.PermissionManager

class PermissionActivity : BaseActivity<CommonVM, ActivityPermissionBinding>() {

    private lateinit var locationLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var calendarLauncher: ActivityResultLauncher<Array<String>>

    override fun createViewModel(): Class<CommonVM> = CommonVM::class.java

    override fun getViewDataBinding(): ActivityPermissionBinding =
        ActivityPermissionBinding.inflate(layoutInflater)


    override fun initView() {
        EventTrackingHelper.logEvent(this, Constants.TrackingKeys.permission_open)

        AdsHelper.loadNative(
            this,
            this,
            frAds = binding.frAds,
            remoteKeyMain = Constants.RemoteKeys.native_per,
            remoteKeySecondary = Constants.RemoteKeys.native_per,
            type = NativeType.NATIVE_LARGE_ABOVE
        )

        // Đăng ký tại đây vì initView chạy trong onCreate, trước khi Activity STARTED
        locationLauncher = registerPermissionLauncher(LOCATION_PERMISSIONS)
        calendarLauncher = registerPermissionLauncher(CALENDAR_PERMISSIONS)

        updatePermissionSwitchStates()

        setupPermissionSwitch(binding.swLocation, LOCATION_PERMISSIONS, "LOCATION", locationLauncher)
        setupPermissionSwitch(binding.swCalendar, CALENDAR_PERMISSIONS, "CALENDAR", calendarLauncher)

        binding.tvContinue.tap {
            EventTrackingHelper.logEvent(this, Constants.TrackingKeys.permission_continue_click)
            showActivity(SetWallpaperActivity::class.java, null)
            finishAffinity()
        }

        loadAds()
    }

    /** Có kết quả xin quyền: cập nhật công tắc. Bị từ chối hẳn thì mời mở Cài đặt của app. */
    private fun registerPermissionLauncher(permissions: Array<String>): ActivityResultLauncher<Array<String>> =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            updatePermissionSwitchStates()
            // Kết quả rỗng nghĩa là yêu cầu bị hệ thống hủy giữa chừng, không phải người dùng từ chối
            if (result.isEmpty()) return@registerForActivityResult
            val canAskAgain = permissions.any { PermissionManager.shouldShowRequestPermissionRationale(this, it) }
            if (!isGranted(permissions) && !canAskAgain) {
                showPermissionSettingsDialog()
            }
        }

    /** Gạt bật thì xin quyền. Quyền đã cấp chỉ tắt được trong Cài đặt nên công tắc bị khóa ở trạng thái bật. */
    private fun setupPermissionSwitch(
        switch: CompoundButton,
        permissions: Array<String>,
        trackingName: String,
        launcher: ActivityResultLauncher<Array<String>>
    ) {
        switch.setOnClickListener {
            if (!switch.isChecked) return@setOnClickListener
            EventTrackingHelper.logEventWithAParam(this, Constants.TrackingKeys.permission_allow_click, "per_name", trackingName)
            AppOpenManager.getInstance().disableAppResumeWithActivity(PermissionActivity::class.java)
            launcher.launch(permissions)
        }
    }

    /** Vị trí có hai mức, người dùng chỉ cho mức gần đúng cũng đủ dùng. */
    private fun isGranted(permissions: Array<String>): Boolean =
        permissions.any { PermissionManager.hasPermission(it, this) }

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
        bindSwitch(binding.swLocation, isGranted(LOCATION_PERMISSIONS))
        bindSwitch(binding.swCalendar, isGranted(CALENDAR_PERMISSIONS))
    }

    private fun bindSwitch(switch: CompoundButton, granted: Boolean) {
        switch.isChecked = granted
        switch.isEnabled = !granted
    }

    override fun bindViewModel() {

    }

    private fun loadAds(){
        AdsHelper.loadNative(
            activity = this,
            lifecycleOwner = this,
            frAds = binding.frAds,
            remoteKeyMain = Constants.RemoteKeys.native_per,
            type = NativeType.NATIVE_LARGE_ABOVE
        )
        binding.frAds.setupCtaZoomAnimation()
    }

    private companion object {
        /** Widget và màn Thời tiết */
        val LOCATION_PERMISSIONS = arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )

        /** Widget Lịch */
        val CALENDAR_PERMISSIONS = arrayOf(Manifest.permission.READ_CALENDAR)
    }
}
