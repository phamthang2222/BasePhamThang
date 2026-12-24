package com.phamthang.launcher.presentation.home.controller

import com.phamthang.launcher.presentation.home.dialog.DeleteDialog
import com.phamthang.launcher.presentation.home.dialog.ReadyToTryDialog
import com.phamthang.launcher.presentation.home.library.LibraryFolderOverlay
import com.phamthang.launcher.presentation.home.menu.GlassContextMenu
import com.phamthang.launcher.presentation.home.options.GlassOptionSheet
import com.phamthang.launcher.presentation.home.wallpaper.WallpaperPickerPanel

/**
 * Gom mọi lớp phủ có thể nằm đè lên màn Home (hộp thoại, menu, bảng chọn, folder, tìm kiếm).
 *
 * Nút Back, nút Home, cử chỉ kéo thả và lời mời đặt mặc định đều cần biết "đang có gì đè lên Home không",
 * nên chỉ hỏi ở một chỗ này. Thêm lớp phủ mới thì khai báo ở đây là đủ.
 */
internal class LauncherOverlays(
    val readyDialog: ReadyToTryDialog,
    val deleteDialog: DeleteDialog,
    val contextMenu: GlassContextMenu,
    val wallpaperPicker: WallpaperPickerPanel,
    val optionSheet: GlassOptionSheet,
    val libraryFolder: LibraryFolderOverlay,
    val spotlight: SpotlightController,
) {
    /** true nếu có ít nhất một lớp phủ đang mở. */
    val isAnyShowing: Boolean
        get() = readyDialog.isShowing || deleteDialog.isShowing || contextMenu.isShowing ||
            wallpaperPicker.isShowing || optionSheet.isShowing || libraryFolder.isShowing || spotlight.isShowing

    /** Đóng lớp phủ nằm trên cùng. Trả về false nếu không có lớp nào đang mở. */
    fun dismissTop(): Boolean {
        when {
            readyDialog.isShowing -> readyDialog.dismiss()
            deleteDialog.isShowing -> deleteDialog.dismiss()
            contextMenu.isShowing -> contextMenu.dismiss()
            wallpaperPicker.isShowing -> wallpaperPicker.dismiss()
            optionSheet.isShowing -> optionSheet.dismiss()
            libraryFolder.isShowing -> libraryFolder.dismiss()
            spotlight.isShowing -> spotlight.hide()
            else -> return false
        }
        return true
    }
}
