package com.phamthang.base.utils

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.phamthang.base.extention.toast
import com.phamthang.launcher.utils.DefaultLauncherHelper
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import com.phamthang.launcher.R as LauncherR

/**
 * Mở hộp thoại của hệ thống để đặt app làm launcher mặc định; đang là mặc định rồi thì mở trang chọn launcher.
 * Phải tạo cùng lúc với activity vì có đăng ký nhận kết quả.
 */
class DefaultLauncherRequester(private val activity: ComponentActivity) {

    private var requestedAt = 0L

    private val launcher =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { onReturned() }

    fun request() {
        requestedAt = SystemClock.elapsedRealtime()
        open(DefaultLauncherHelper.createRequestIntent(activity))
    }

    /**
     * Người dùng từng chọn "Không hỏi lại" thì hệ thống đóng hộp thoại ngay, bấm nút như không có gì xảy ra:
     * lúc đó mở trang chọn launcher trong Cài đặt.
     */
    private fun onReturned() {
        val closedInstantly = SystemClock.elapsedRealtime() - requestedAt < INSTANT_CLOSE_MS
        requestedAt = 0L
        if (closedInstantly && !DefaultLauncherHelper.isDefaultLauncher(activity)) {
            open(DefaultLauncherHelper.homeSettingsIntent())
        }
    }

    /** Mở [intent]; máy không có trang đó thì mở Cài đặt chung. */
    private fun open(intent: Intent) {
        // Quay về từ hộp thoại hệ thống thì không hiện quảng cáo mở lại app.
        AppOpenManager.getInstance().disableAppResumeWithActivity(activity.javaClass)
        try {
            launcher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            runCatching { activity.startActivity(DefaultLauncherHelper.fallbackIntent()) }
                .onFailure { activity.toast(activity.getString(LauncherR.string.launcher_settings_failed)) }
        }
    }

    private companion object {
        /** Ngắn hơn mức này thì người dùng chưa kịp nhìn thấy hộp thoại. */
        const val INSTANT_CLOSE_MS = 400L
    }
}
