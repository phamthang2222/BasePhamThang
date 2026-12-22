package com.phamthang.launcher.ui.controller

import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.ImageView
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

/**
 * Nội dung các menu (nút Sửa, nhấn giữ app, nhấn giữ widget) và việc cần làm khi chọn từng mục.
 *
 * @param onHideApp chọn "Hide App" cho một app.
 * @param onSelectApp chọn "Select": vào chế độ chọn nhiều app, bắt đầu từ app này.
 */
class HomeMenus(
    private val context: Context,
    private val contextMenu: GlassContextMenu,
    private val sheets: HomeOptionSheets,
    private val widgetData: WidgetDataController,
    private val externalApps: ExternalAppLauncher,
    private val appDelete: AppDeleteController,
    private val navigator: LauncherNavigator,
    private val viewModel: LauncherViewModel,
    private val iconProvider: IconProvider,
    private val currentState: () -> LauncherUiState,
    private val onHideApp: (LauncherApp) -> Unit,
    private val onSelectApp: (LauncherApp) -> Unit,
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

    /** Menu khi nhấn giữ icon (Figma 30049:68291): icon được nhấc lên trên nền mờ, bảng trắng bên cạnh. */
    fun showAppMenu(app: LauncherApp, anchor: View) {
        contextMenu.show(anchor, appMenuItems(app), liftedIcon(app, anchor), GlassContextMenu.Style.APP) { item ->
            when (item.id) {
                REMOVE_APP -> appDelete.askDelete(app)
                EDIT -> viewModel.enterEditMode()
                ADD_HOME -> viewModel.addToHome(app.key)
                HIDE_APP -> onHideApp(app)
                SELECT -> onSelectApp(app)
                APP_INFO -> externalApps.openAppInfo(app)
            }
        }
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

    /**
     * Năm mục theo Figma. Edit chỉ hiện khi chưa ở chế độ sửa. App chỉ còn trong Thư viện thì không sửa
     * hay chọn được trên màn hình chính, thay vào đó có mục đưa app trở lại màn hình chính.
     */
    private fun appMenuItems(app: LauncherApp): List<GlassContextMenu.Item> {
        val state = currentState()
        val onHome = state.layout.isOnHome(app.key)
        return buildList {
            add(GlassContextMenu.Item(REMOVE_APP, R.string.launcher_app_menu_remove, R.drawable.ic_launcher_app_menu_remove))
            if (onHome && !state.isEditMode) {
                add(GlassContextMenu.Item(EDIT, R.string.launcher_app_menu_edit, R.drawable.ic_launcher_app_menu_edit))
            }
            if (!onHome) {
                add(GlassContextMenu.Item(ADD_HOME, R.string.launcher_add_to_home, R.drawable.ic_launcher_app_menu_edit))
            }
            add(GlassContextMenu.Item(HIDE_APP, R.string.launcher_app_menu_hide, R.drawable.ic_launcher_app_menu_hide))
            if (onHome) {
                add(GlassContextMenu.Item(SELECT, R.string.launcher_app_menu_select, R.drawable.ic_launcher_app_menu_select))
            }
            add(GlassContextMenu.Item(APP_INFO, R.string.launcher_app_menu_info, R.drawable.ic_launcher_app_menu_info))
        }
    }

    /** Ảnh icon được "nhấc lên" khi mở menu: ưu tiên icon đã tải, không có thì lấy ảnh đang hiện. */
    private fun liftedIcon(app: LauncherApp, anchor: View): Drawable? =
        iconProvider.getCached(app.key)?.let { BitmapDrawable(resources, it) }
            ?: (anchor as? ImageView)?.drawable?.constantState?.newDrawable(resources)

    /** Mã của từng mục menu, chỉ dùng để biết mục nào vừa được chọn. */
    private companion object {
        const val EDIT = 101
        const val REMOVE_APP = 102
        const val HIDE_APP = 103
        const val SELECT = 104
        const val ADD_HOME = 106
        const val APP_INFO = 107
        const val WALLPAPER = 109
        const val GRID = 100
        const val TRANSITION = 111
        const val ADD_WIDGET = 112
        const val REMOVE_WIDGET = 113
        const val WEATHER_PLACE = 114
        const val SETTING = 115
    }
}
