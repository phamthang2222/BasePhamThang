package com.phamthang.launcher.ui.controller

import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.ImageView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.drawToBitmap
import com.phamthang.launcher.R
import com.phamthang.launcher.model.HomeWidget
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.navigation.LauncherNavigator
import com.phamthang.launcher.ui.LauncherUiState
import com.phamthang.launcher.ui.LauncherViewModel
import com.phamthang.launcher.ui.menu.GlassContextMenu
import com.phamthang.launcher.utils.IconProvider

/** Nội dung các menu kính (nút Sửa, nhấn giữ app, nhấn giữ widget) và việc cần làm khi chọn từng mục. */
class HomeMenus(
    private val context: Context,
    private val contextMenu: GlassContextMenu,
    private val sheets: HomeOptionSheets,
    private val widgetData: WidgetDataController,
    private val externalApps: ExternalAppLauncher,
    private val navigator: LauncherNavigator,
    private val viewModel: LauncherViewModel,
    private val iconProvider: IconProvider,
    private val currentState: () -> LauncherUiState,
) {
    private val resources = context.resources

    /** Menu của nút Sửa trên thanh chỉnh sửa. */
    fun showEditMenu(anchor: View) {
        val items = listOf(
            GlassContextMenu.Item(ADD_WIDGET, R.string.launcher_widget_add, R.drawable.ic_launcher_menu_widget),
            GlassContextMenu.Item(SETTING, R.string.launcher_setting, R.drawable.ic_launcher_menu_setting),
        )
        contextMenu.show(anchor, items, lifted = null, onSelect = { item ->
            when (item.id) {
                WALLPAPER -> sheets.showWallpaperPicker()
                GRID -> sheets.showGridPicker()
                TRANSITION -> sheets.showTransitionPicker()
                ADD_WIDGET ->{
//                    sheets.showWidgetGallery()
                    viewModel.exitEditMode()
                    navigator.openAddWidget(context)
                }
                SETTING -> {
                    viewModel.exitEditMode()
                    navigator.openSettings(context)
                }
            }
        })
    }

    /** Menu khi nhấn giữ icon: icon được nhấc lên trên nền mờ, mục Xoá ứng dụng màu đỏ. */
    fun showAppMenu(app: LauncherApp, anchor: View) {
        val pageIndex = currentState().layout.pageIndexOf(app.key)
        contextMenu.show(anchor, appMenuItems(app, pageIndex), liftedIcon(app, anchor), onSelect = { item ->
            when (item.id) {
                EDIT -> viewModel.enterEditMode()
                TOGGLE_DOCK -> viewModel.toggleDock(app.key)
                PREV_PAGE -> viewModel.moveToPage(app.key, pageIndex - 1)
                NEXT_PAGE -> viewModel.moveToPage(app.key, pageIndex + 1)
                REMOVE_HOME -> viewModel.removeFromHome(app.key)
                ADD_HOME -> viewModel.addToHome(app.key)
                APP_INFO -> externalApps.openAppInfo(app)
                UNINSTALL -> externalApps.uninstallApp(app)
            }
        })
    }

    /** Menu khi nhấn giữ widget: Sửa màn hình chính, Đổi vị trí (chỉ Thời tiết), Xoá widget. */
    fun showWidgetMenu(widget: HomeWidget, anchor: View) {
        val items = buildList {
            /* if (!currentState().isEditMode) {
                 add(GlassContextMenu.Item(EDIT, R.string.launcher_edit_home, R.drawable.ic_launcher_menu_edit))
             }
             if (widget.kind == WidgetKind.WEATHER) {
                 add(GlassContextMenu.Item(WEATHER_PLACE, R.string.launcher_weather_choose_place, R.drawable.ic_launcher_menu_location))
             }*/
            add(GlassContextMenu.Item(REMOVE_WIDGET, R.string.launcher_widget_remove, R.drawable.ic_launcher_menu_remove, destructive = true))
        }
        val lifted = runCatching { BitmapDrawable(resources, anchor.drawToBitmap()) }.getOrNull()
        contextMenu.show(anchor, items, lifted, onSelect = { item ->
            when (item.id) {
                EDIT -> viewModel.enterEditMode()
                WEATHER_PLACE -> widgetData.showWeatherPlaceDialog()
                REMOVE_WIDGET -> viewModel.removeWidget(widget.key)
            }
        })
    }

    /** Bấm dấu trừ trên icon ở chế độ sửa: hỏi chỉ gỡ khỏi màn hình chính hay xoá hẳn app. */
    fun showRemoveAppDialog(app: LauncherApp) {
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.launcher_remove_dialog_title, app.label))
            .setMessage(R.string.launcher_remove_dialog_message)
            .setPositiveButton(R.string.launcher_remove_from_home) { _, _ -> viewModel.removeFromHome(app.key) }
            .setNeutralButton(R.string.launcher_uninstall) { _, _ -> externalApps.uninstallApp(app) }
            .setNegativeButton(R.string.launcher_cancel, null)
            .show()
    }

    /**
     * Các mục tuỳ theo app đang nằm ở đâu: trên trang Home, trong Dock, hay chỉ có trong Thư viện.
     *
     * @param pageIndex trang Home đang chứa app; âm nếu app không nằm trên trang nào.
     */
    private fun appMenuItems(app: LauncherApp, pageIndex: Int): List<GlassContextMenu.Item> {
        val state = currentState()
        val inDock = state.layout.isInDock(app.key)
        val onHome = pageIndex >= 0 || inDock
        return buildList {
            add(GlassContextMenu.Item(UNINSTALL, R.string.launcher_uninstall, R.drawable.ic_launcher_menu_delete, destructive = true))
            if (!state.isEditMode && onHome) {
                add(GlassContextMenu.Item(EDIT, R.string.launcher_edit_home, R.drawable.ic_launcher_menu_edit))
            }
            if (onHome) {
                val dockLabel = if (inDock) R.string.launcher_remove_from_dock else R.string.launcher_add_to_dock
                add(GlassContextMenu.Item(TOGGLE_DOCK, dockLabel, R.drawable.ic_launcher_menu_dock))
            }
            if (pageIndex > 0) {
                add(GlassContextMenu.Item(PREV_PAGE, R.string.launcher_move_prev_page, R.drawable.ic_launcher_menu_prev))
            }
            if (pageIndex >= 0) {
                add(GlassContextMenu.Item(NEXT_PAGE, R.string.launcher_move_next_page, R.drawable.ic_launcher_menu_next))
            }
            if (onHome) {
                add(GlassContextMenu.Item(REMOVE_HOME, R.string.launcher_remove_from_home, R.drawable.ic_launcher_menu_remove))
            } else {
                add(GlassContextMenu.Item(ADD_HOME, R.string.launcher_add_to_home, R.drawable.ic_launcher_menu_add))
            }
            add(GlassContextMenu.Item(APP_INFO, R.string.launcher_app_info, R.drawable.ic_launcher_menu_info))
        }
    }

    /** Ảnh icon được "nhấc lên" khi mở menu: ưu tiên icon đã tải, không có thì lấy ảnh đang hiện. */
    private fun liftedIcon(app: LauncherApp, anchor: View): Drawable? =
        iconProvider.getCached(app.key)?.let { BitmapDrawable(resources, it) }
            ?: (anchor as? ImageView)?.drawable?.constantState?.newDrawable(resources)

    /** Mã của từng mục menu, chỉ dùng để biết mục nào vừa được chọn. */
    private companion object {
        const val EDIT = 101
        const val TOGGLE_DOCK = 102
        const val PREV_PAGE = 103
        const val NEXT_PAGE = 104
        const val REMOVE_HOME = 105
        const val ADD_HOME = 106
        const val APP_INFO = 107
        const val UNINSTALL = 108
        const val WALLPAPER = 109
        const val GRID = 100
        const val TRANSITION = 111
        const val ADD_WIDGET = 112
        const val REMOVE_WIDGET = 113
        const val WEATHER_PLACE = 114
        const val SETTING = 115
    }
}
