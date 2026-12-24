package com.phamthang.launcher.presentation.home.controller

import android.content.Context
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.presentation.home.state.LauncherUiState
import com.phamthang.launcher.presentation.home.LauncherViewModel
import com.phamthang.launcher.presentation.home.dialog.DeleteDialog

/**
 * Xoá app: hỏi bằng [DeleteDialog] rồi gỡ khỏi màn hình chính (app vẫn còn trong Thư viện) hoặc gỡ cài đặt.
 * Dùng cho mục "Remove App" của menu, dấu trừ ở chế độ sửa và nút thùng rác ở chế độ chọn nhiều app.
 */
internal class AppDeleteController(
    private val context: Context,
    private val dialog: DeleteDialog,
    private val uninstaller: AppUninstaller,
    private val viewModel: LauncherViewModel,
    private val currentState: () -> LauncherUiState.Ready?,
) {

    /**
     * Hỏi xoá một app. App chỉ còn trong Thư viện thì không có nút "Delete from Home screen";
     * mục Setting của launcher thì không có nút gỡ cài đặt, vì đó là gỡ chính launcher.
     */
    fun askDelete(app: LauncherApp) {
        dialog.show(
            title = context.getString(R.string.launcher_delete_title, app.label),
            onDeleteFromHome = { viewModel.removeFromHome(setOf(app.key)) }
                .takeIf { currentState()?.layout?.isOnHome(app.key) == true },
            onDeleteApp = { uninstaller.uninstall(listOf(app)) }.takeUnless { app.isLauncherSettings },
        )
    }

    /**
     * Hỏi xoá các app và widget đang được chọn; xoá xong thì thoát chế độ chọn.
     * Widget và mục Setting của launcher không phải app riêng nên ở cả hai cách xoá đều chỉ bị gỡ khỏi màn hình chính.
     */
    fun askDeleteSelected() {
        val state = currentState() ?: return
        val keys = state.selectedOnHome
        if (keys.isEmpty()) return
        val apps = keys.mapNotNull { state.apps[it] }
        val uninstallable = apps.filterNot { it.isLauncherSettings }
        val homeOnlyKeys = keys - uninstallable.map { it.key }.toSet()
        val title = apps.singleOrNull()?.takeIf { keys.size == 1 }
            ?.let { context.getString(R.string.launcher_delete_title, it.label) }
            ?: context.resources.getQuantityString(R.plurals.launcher_delete_title_many, keys.size, keys.size)
        val deleteApps = {
            viewModel.removeFromHome(homeOnlyKeys)
            viewModel.exitSelectMode()
            uninstaller.uninstall(uninstallable)
        }
        dialog.show(
            title = title,
            onDeleteFromHome = {
                viewModel.removeFromHome(keys)
                viewModel.exitSelectMode()
            },
            onDeleteApp = deleteApps.takeIf { uninstallable.isNotEmpty() },
        )
    }
}
