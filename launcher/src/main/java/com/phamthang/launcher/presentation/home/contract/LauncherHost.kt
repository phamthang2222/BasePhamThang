package com.phamthang.launcher.presentation.home.contract

import android.view.View
import android.widget.ImageView
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot

/**
 * Những gì các adapter và ô trên lưới cần từ màn hình chứa chúng ([LauncherActivity]).
 * Nhờ interface này, adapter không phải biết tới Activity hay ViewModel.
 */
interface LauncherHost {

    // region Trạng thái để vẽ

    /** Đang ở chế độ sửa: icon lắc và có dấu trừ. */
    val isEditMode: Boolean

    /** Đang ở chế độ chọn nhiều app: mỗi app và widget trên trang Home có ô chọn. */
    val isSelectMode: Boolean

    /** App hoặc widget [key] có đang được chọn không. */
    fun isSelected(key: String): Boolean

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

    /** Số lượng badge thông báo hiện tại của [packageName]. */
    fun badgeCount(packageName: String): Int

    /** Gắn icon của [app] vào [imageView]; chưa có sẵn thì tải ngầm rồi gắn sau. */
    fun bindIcon(imageView: ImageView, app: LauncherApp)

    // endregion

    // region Chạm vào app và widget

    /** Bấm icon: mở app, mở menu của app nếu đang ở chế độ sửa, hoặc chọn / bỏ chọn ở chế độ chọn. */
    fun onAppClick(app: LauncherApp, anchor: View)

    /** Nhấn giữ icon trong Thư viện hoặc kết quả tìm kiếm. */
    fun onAppLongClick(app: LauncherApp, anchor: View)

    /** Bấm dấu trừ trên icon ở chế độ sửa. */
    fun onRemoveBadgeClick(app: LauncherApp)

    /** Bấm widget: mở app liên quan, mở menu của widget ở chế độ sửa, hoặc chọn / bỏ chọn ở chế độ chọn. */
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
