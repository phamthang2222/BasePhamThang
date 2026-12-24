package com.phamthang.launcher.presentation.home.controller

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.net.Uri
import android.os.Process
import android.os.UserManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.annotation.StringRes
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.app.LauncherApp

/**
 * Mọi chỗ launcher mở app khác hoặc màn hình của hệ thống.
 * Máy không có màn hình đó, hoặc bị chặn, thì hiện thông báo ngắn thay vì crash.
 *
 * @param openLauncherSettings mở màn Setting của launcher, khi chạm vào mục Setting trong danh sách app.
 */
internal class ExternalAppLauncher(
    private val context: Context,
    private val openLauncherSettings: () -> Unit,
    private val onAppLaunched: (key: String) -> Unit,
) {

    /** Mở [app] với hiệu ứng phóng to từ icon [anchor]; mục Setting thì mở màn Setting của launcher. */
    fun launchApp(app: LauncherApp, anchor: View) {
        if (app.isLauncherSettings) {
            openLauncherSettings()
            onAppLaunched(app.key)
            return
        }
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val userManager = context.getSystemService(UserManager::class.java)
        val user = userManager?.getUserForSerialNumber(app.userSerial) ?: Process.myUserHandle()
        val bounds = Rect().also { anchor.getGlobalVisibleRect(it) }
        val options = ActivityOptions.makeScaleUpAnimation(anchor, 0, 0, anchor.width, anchor.height).toBundle()
        // Dùng LauncherApps để mở được cả app trong hồ sơ công việc (userSerial khác người dùng chính).
        runCatching {
            launcherApps?.startMainActivity(ComponentName(app.packageName, app.activityName), user, bounds, options)
                ?: error("LauncherApps unavailable")
        }.onSuccess {
            onAppLaunched(app.key)
        }.onFailure { showToast(R.string.launcher_open_failed) }
    }

    /** Màn "Thông tin ứng dụng" trong Cài đặt. */
    fun openAppInfo(app: LauncherApp) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(app))
        startSafely(intent, R.string.launcher_settings_failed)
    }

    /** Danh sách báo thức trong app Đồng hồ. */
    fun openAlarms() = startSafely(Intent(AlarmClock.ACTION_SHOW_ALARMS), R.string.launcher_open_failed)

    /** Trang sử dụng pin trong Cài đặt. */
    fun openBatterySettings() =
        startSafely(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), R.string.launcher_settings_failed)

    /** Mở app Lịch ở ngày hôm nay. */
    fun openCalendarToday() {
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").also {
            ContentUris.appendId(it, System.currentTimeMillis())
        }.build()
        startSafely(Intent(Intent.ACTION_VIEW, uri), R.string.launcher_open_failed)
    }

    /** Mở [intent]; không mở được thì hiện thông báo [errorRes]. */
    fun startSafely(intent: Intent, @StringRes errorRes: Int) {
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            showToast(errorRes)
        } catch (e: SecurityException) {
            showToast(errorRes)
        }
    }

    /** Hiện thông báo ngắn. */
    fun showToast(@StringRes messageRes: Int) =
        Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show()

    private fun packageUri(app: LauncherApp): Uri = Uri.fromParts("package", app.packageName, null)
}
