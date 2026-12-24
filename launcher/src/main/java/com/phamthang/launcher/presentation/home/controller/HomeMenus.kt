package com.phamthang.launcher.presentation.home.controller

import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.ImageView
import androidx.core.view.drawToBitmap
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.presentation.navigation.LauncherNavigator
import com.phamthang.launcher.presentation.home.state.LauncherUiState
import com.phamthang.launcher.presentation.home.LauncherViewModel
import com.phamthang.launcher.presentation.home.menu.GlassContextMenu
import com.phamthang.launcher.platform.icon.IconProvider

/**
 * Nội dung các menu (nút Sửa, nhấn giữ app, nhấn giữ widget) và việc cần làm khi chọn từng mục.
 *
 * @param onHideApp chọn "Hide App" cho một app.
 * @param onSelectApp chọn "Select": vào chế độ chọn nhiều app, bắt đầu từ app này.
 */
internal class HomeMenus(
    private val context: Context,
    private val contextMenu: GlassContextMenu,
    private val sheets: HomeOptionSheets,
    private val widgetData: WidgetDataController,
    private val externalApps: ExternalAppLauncher,
    private val appDelete: AppDeleteController,
    private val navigator: LauncherNavigator,
    private val viewModel: LauncherViewModel,
    private val iconProvider: IconProvider,
    private val currentState: () -> LauncherUiState.Ready?,
    private val currentPage: () -> Int = { 0 },
    private val onHideApp: (LauncherApp) -> Unit,
    private val onSelectApp: (LauncherApp) -> Unit,
) {
    private val resources = context.resources

    /** Menu của nút Sửa trên thanh chỉnh sửa (Figma 30037:44399). */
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
                ADD_WIDGET -> {
                    viewModel.exitEditMode()
                    navigator.openAddWidget(context, currentPage())
                }
                SETTING -> {
                    viewModel.exitEditMode()
                    navigator.openSettings(context)
                }
            }
        })
    }

    /** Menu khi nhấn giữ icon (Figma 30049:68291): icon được nhấc lên trên lớp tối, bảng trắng bên cạnh. */
    fun showAppMenu(app: LauncherApp, anchor: View) {
        val minWidth = resources.getDimensionPixelSize(R.dimen.launcher_app_menu_min_width)
        contextMenu.show(anchor, appMenuItems(app), liftedIcon(app, anchor), minWidth) { item ->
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

    /** Menu khi nhấn giữ widget (Figma 30049:81051): chọn 3 cỡ, Edit Homescreen, Remove widget. */
    fun showWidgetMenu(widget: HomeWidget, anchor: View) {
        val state = currentState() ?: return
        val currentSize = state.layout.findItem(widget.key)?.let { WidgetSize.of(it) } ?: WidgetSize.SMALL
        val lifted = runCatching { BitmapDrawable(resources, anchor.drawToBitmap()) }.getOrNull()
        contextMenu.showWidgetMenu(
            anchor = anchor,
            lifted = lifted,
            currentSize = currentSize,
            supportedSizes = widget.kind.supportedSizes,
            showEditHome = !state.isEditMode,
            onResize = { size -> viewModel.resizeWidget(widget.key, size) },
            onEditHome = { viewModel.enterEditMode() },
            onRemove = { viewModel.removeWidget(widget.key) },
        )
    }

    /**
     * Năm mục theo Figma. Edit chỉ hiện khi chưa ở chế độ sửa. App chỉ còn trong Thư viện thì không sửa
     * hay chọn được trên màn hình chính, thay vào đó có mục đưa app trở lại màn hình chính.
     * Mục Setting của launcher không ẩn được (vì hiện lại app ẩn phải vào chính màn Setting) và không gỡ cài đặt được.
     */
    private fun appMenuItems(app: LauncherApp): List<GlassContextMenu.Item> {
        val state = currentState() ?: return emptyList()
        val onHome = state.layout.isOnHome(app.key)
        return buildList {
            if (onHome || !app.isLauncherSettings) {
                add(GlassContextMenu.Item(REMOVE_APP, R.string.launcher_app_menu_remove, R.drawable.ic_launcher_app_menu_remove))
            }
            if (onHome && !state.isEditMode) {
                add(GlassContextMenu.Item(EDIT, R.string.launcher_app_menu_edit, R.drawable.ic_launcher_app_menu_edit))
            }
            if (!onHome) {
                add(GlassContextMenu.Item(ADD_HOME, R.string.launcher_add_to_home, R.drawable.ic_launcher_app_menu_edit))
            }
            if (!app.isLauncherSettings) {
                add(GlassContextMenu.Item(HIDE_APP, R.string.launcher_app_menu_hide, R.drawable.ic_launcher_app_menu_hide))
            }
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
