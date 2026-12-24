package com.phamthang.launcher.presentation.home.controller

import android.content.ActivityNotFoundException
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.doOnLayout
import com.phamthang.launcher.R
import com.phamthang.launcher.presentation.home.dialog.ReadyToTryDialog
import com.phamthang.launcher.platform.system.DefaultLauncherHelper

/**
 * Mời đặt launcher làm Màn hình chính mặc định bằng hộp thoại "Ready to try it out?",
 * mỗi lần vào launcher mà app chưa là mặc định.
 *
 * Phải tạo trong onCreate vì có đăng ký nhận kết quả từ hộp thoại hệ thống.
 *
 * @param canShow false khi đang có việc khác trên màn hình (đang sửa, đang kéo icon, có lớp phủ mở).
 */
internal class DefaultLauncherPrompt(
    private val activity: ComponentActivity,
    private val root: View,
    private val dialog: ReadyToTryDialog,
    private val externalApps: ExternalAppLauncher,
    private val canShow: () -> Boolean,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val showRunnable = Runnable { showIfNeeded() }

    /** Vừa quay về từ hộp thoại đặt mặc định của hệ thống: không mời lại ngay ở lần onResume đó. */
    private var skipNext = false

    private val roleRequest =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { skipNext = true }

    /** Gọi ở onResume. Chờ Home vẽ xong mới hiện hộp thoại. */
    fun schedule() {
        cancel()
        if (skipNext) {
            skipNext = false
            return
        }
        if (DefaultLauncherHelper.isDefaultLauncher(activity)) return
        root.doOnLayout { handler.postDelayed(showRunnable, SHOW_DELAY_MS) }
    }

    /** Gọi khi rời launcher: bỏ lời mời chưa kịp hiện. */
    fun cancel() = handler.removeCallbacks(showRunnable)

    /** Kiểm tra lại lúc sắp hiện, vì trong lúc chờ người dùng có thể đã mở việc khác. */
    private fun showIfNeeded() {
        if (activity.isFinishing || !canShow()) return
        if (DefaultLauncherHelper.isDefaultLauncher(activity)) return
        dialog.show(onSetDefault = ::requestDefaultLauncher)
    }

    /** Mở hộp thoại chọn mặc định của hệ thống; máy không có thì mở trang Cài đặt tương ứng. */
    private fun requestDefaultLauncher() {
        try {
            roleRequest.launch(DefaultLauncherHelper.createRequestIntent(activity))
        } catch (e: ActivityNotFoundException) {
            externalApps.startSafely(DefaultLauncherHelper.fallbackIntent(), R.string.launcher_settings_failed)
        }
    }

    private companion object {
        /** Chờ Home vẽ xong rồi mới hiện hộp thoại. */
        const val SHOW_DELAY_MS = 450L
    }
}
