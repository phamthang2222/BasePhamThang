package com.phamthang.launcher.ui

import android.view.View
import android.widget.ImageView
import com.phamthang.launcher.model.HomeWidget
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.ui.homewidget.WidgetSnapshot
import com.phamthang.launcher.ui.library.LibraryBox

/**
 * Những gì các adapter và ô trên lưới cần từ màn hình chứa chúng ([LauncherActivity]).
 * Nhờ interface này, adapter không phải biết tới Activity hay ViewModel.
 */
interface LauncherHost {

    // region Trạng thái để vẽ

    /** Đang ở chế độ sửa: icon lắc và có dấu trừ. */
    val isEditMode: Boolean

    /** Key của icon đang được kéo (ẩn ô thật để chỉ thấy icon nổi); null nếu không kéo. */
    val hiddenKey: String?

    /** Cỡ icon (px) và cỡ chữ tên app (px) trên trang Home và Dock, theo lưới và cài đặt cỡ chữ. */
    val pageIconSize: Int
    val pageLabelSize: Float

    /** Có hiện tên app dưới icon trên các trang Home không (cài đặt Hide app name). */
    val showPageLabels: Boolean

    /** Dữ liệu hiện tại cho widget (giờ, pin, thời tiết, lịch). */
    val widgetSnapshot: WidgetSnapshot

    /** App mới cài, chưa mở lần nào: hiện chấm xanh trước tên. */
    fun isNewApp(key: String): Boolean

    /** Gắn icon của [app] vào [imageView]; chưa có sẵn thì tải ngầm rồi gắn sau. */
    fun bindIcon(imageView: ImageView, app: LauncherApp)

    // endregion

    // region Chạm vào app và widget

    /** Bấm icon: mở app, hoặc mở menu của app nếu đang ở chế độ sửa. */
    fun onAppClick(app: LauncherApp, anchor: View)

    /** Nhấn giữ icon trong Thư viện hoặc kết quả tìm kiếm. */
    fun onAppLongClick(app: LauncherApp, anchor: View)

    /** Bấm dấu trừ trên icon ở chế độ sửa. */
    fun onRemoveBadgeClick(app: LauncherApp)

    /** Bấm widget: mở app liên quan, hoặc mở menu của widget nếu đang ở chế độ sửa. */
    fun onWidgetClick(widget: HomeWidget, anchor: View)

    /** Bấm dấu trừ trên widget ở chế độ sửa. */
    fun onWidgetRemoveClick(widget: HomeWidget)

    // endregion

    // region Thư viện ứng dụng

    /** Các box của Thư viện ứng dụng. */
    fun buildLibraryBoxes(): List<LibraryBox>

    /** App cho danh sách tìm kiếm A–Z; [query] trống = mọi app. */
    fun searchLibraryApps(query: String): List<LauncherApp>

    /** Chạm vào box trong Thư viện (cụm icon nhỏ, nền hoặc tên box): mở folder của box đó. */
    fun onLibraryBoxClick(box: LibraryBox, anchor: View)

    // endregion
}
