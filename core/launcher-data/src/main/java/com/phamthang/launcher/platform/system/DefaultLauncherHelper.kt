package com.phamthang.launcher.platform.system

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

/** Kiểm tra và yêu cầu đặt app làm màn hình chính (launcher) mặc định. */
object DefaultLauncherHelper {

    /** App có đang là màn hình chính mặc định không. */
    fun isDefaultLauncher(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == context.packageName
    }

    /**
     * Android 10+: hộp thoại hệ thống của RoleManager (ROLE_HOME).
     * Máy cũ hơn: mở màn cài đặt "Ứng dụng màn hình chính".
     */
    fun createRequestIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return homeSettingsIntent()
    }

    /** Trang chọn "Ứng dụng màn hình chính" trong Cài đặt. */
    fun homeSettingsIntent(): Intent = Intent(Settings.ACTION_HOME_SETTINGS)

    /** Trang Cài đặt chung, dùng khi máy không có trang trên. */
    fun fallbackIntent(): Intent = Intent(Settings.ACTION_SETTINGS)
}
