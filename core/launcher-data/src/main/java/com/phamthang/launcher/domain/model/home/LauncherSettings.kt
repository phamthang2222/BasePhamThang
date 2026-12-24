package com.phamthang.launcher.domain.model.home

/**
 * Tuỳ chọn hiển thị của màn Home. Người dùng đổi ở hai nơi: Chỉnh sửa trên màn Home (lưới, hiệu ứng)
 * và màn "Home layout" trong cài đặt của app (lưới và các mục còn lại).
 *
 * @property grid số cột, số hàng của mỗi trang.
 * @property transition hiệu ứng khi vuốt giữa các trang.
 * @property hideNavigation ẩn thanh điều hướng dưới cùng khi ở màn Home; vuốt từ mép dưới thì thanh hiện tạm.
 * @property autoArrange tự dồn icon vào các ô trống trong từng trang; widget đứng yên.
 * @property hideAppName ẩn tên app dưới icon trên các trang Home.
 * @property flexibleTextSize true = cỡ chữ tên app tự co theo lưới; false = dùng [textSizePercent].
 * @property textSizePercent cỡ chữ tên app so với cỡ chuẩn (%), chỉ dùng khi [flexibleTextSize] tắt.
 */
data class LauncherSettings(
    val grid: GridSize = GridSize.DEFAULT,
    val transition: PageTransition = PageTransition.DEFAULT,
    val hideNavigation: Boolean = true,
    val autoArrange: Boolean = false,
    val hideAppName: Boolean = false,
    val flexibleTextSize: Boolean = true,
    val textSizePercent: Int = DEFAULT_TEXT_SIZE_PERCENT,
) {
    companion object {
        const val MIN_TEXT_SIZE_PERCENT = 80
        const val MAX_TEXT_SIZE_PERCENT = 120
        const val DEFAULT_TEXT_SIZE_PERCENT = 100
    }
}
