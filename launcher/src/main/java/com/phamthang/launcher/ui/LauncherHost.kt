package com.phamthang.launcher.ui

import android.view.View
import android.widget.ImageView
import com.phamthang.launcher.model.HomeWidget
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.ui.homewidget.WidgetSnapshot

/** Các hành động mà adapter và lưới của launcher cần từ màn hình chứa nó. */
interface LauncherHost {
    val isEditMode: Boolean

    /** Key của icon đang được kéo (ẩn ô thật để chỉ thấy icon nổi); null nếu không kéo. */
    val hiddenKey: String?

    /** Cỡ icon (px) và cỡ chữ tên app (px) trên trang Home, co lại theo kích thước lưới. */
    val pageIconSize: Int
    val pageLabelSize: Float

    /** Dữ liệu hiện tại cho widget (giờ, pin, thời tiết, lịch). */
    val widgetSnapshot: WidgetSnapshot

    fun bindIcon(imageView: ImageView, app: LauncherApp)
    fun isNewApp(key: String): Boolean
    fun onAppClick(app: LauncherApp, anchor: View)
    fun onAppLongClick(app: LauncherApp, anchor: View)
    fun onRemoveBadgeClick(app: LauncherApp)
    fun onWidgetClick(widget: HomeWidget, anchor: View)
    fun onWidgetRemoveClick(widget: HomeWidget)
    fun buildLibraryItems(query: String): List<LibraryItem>

    /** Chạm vào box trong Thư viện (cụm icon nhỏ, nền hoặc tên box): mở folder của box đó. */
    fun onLibraryBoxClick(box: LibraryItem.Box, anchor: View)
}

sealed interface LibraryItem {
    /** Một box kính trong Thư viện: [id] ổn định để DiffUtil nhận ra box cũ. */
    data class Box(val id: String, val title: String, val apps: List<LauncherApp>) : LibraryItem

    /** Một app trong kết quả tìm kiếm của Thư viện. */
    data class App(val app: LauncherApp) : LibraryItem
}
