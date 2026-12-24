package com.phamthang.launcher.presentation.home.controller

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.contract.ActivityResultContracts
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.app.LauncherApp

/**
 * Gỡ cài đặt app qua hộp thoại xác nhận của hệ thống. Nhiều app thì hỏi lần lượt:
 * hộp thoại của app trước đóng lại rồi mới mở hộp thoại của app sau.
 *
 * Phải tạo trong onCreate của Activity, vì cần đăng ký nhận kết quả trước khi Activity hiện lên.
 */
internal class AppUninstaller(
    caller: ActivityResultCaller,
    private val onFailed: (messageRes: Int) -> Unit,
) {
    /** Package của các app còn chờ hỏi gỡ. */
    private val pending = ArrayDeque<String>()

    // Kết quả trả về không cho biết chắc app đã gỡ chưa; màn Home tự cập nhật khi danh sách app thay đổi.
    private val dialog = caller.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { askNext() }

    /** Hỏi gỡ từng app trong [apps]; app có nhiều icon (cùng package) chỉ hỏi một lần. */
    fun uninstall(apps: List<LauncherApp>) {
        pending.clear()
        pending.addAll(apps.map { it.packageName }.distinct())
        askNext()
    }

    /** Mở hộp thoại gỡ của app tiếp theo, nếu còn. */
    private fun askNext() {
        val packageName = pending.removeFirstOrNull() ?: return
        try {
            dialog.launch(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null)))
        } catch (e: ActivityNotFoundException) {
            onUnavailable()
        } catch (e: SecurityException) {
            onUnavailable()
        }
    }

    /** Máy không mở được hộp thoại gỡ: báo một lần, không thử tiếp các app còn lại. */
    private fun onUnavailable() {
        pending.clear()
        onFailed(R.string.launcher_settings_failed)
    }
}
