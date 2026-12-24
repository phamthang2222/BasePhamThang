package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.theme.ThemeItem

/**
 * Áp dụng từng phần của theme lên màn Home: tải ảnh về bộ nhớ app, tải đủ rồi mới đổi giao diện.
 * Tải hoặc áp dụng lỗi thì Home giữ nguyên như trước. `onProgress` nhận phần trăm tải, từ 0 tới 100.
 */
interface ThemeApplyRepository {

    suspend fun applyIcons(theme: ThemeItem, onProgress: (Int) -> Unit = {}): Result<Unit>

    /** Đặt hình nền cho cả màn Home và màn khoá, cắt vừa màn hình [screenWidth] x [screenHeight] px. */
    suspend fun applyWallpaper(
        theme: ThemeItem,
        screenWidth: Int,
        screenHeight: Int,
        onProgress: (Int) -> Unit = {},
    ): Result<Unit>

    /**
     * Đổi giao diện các widget thuộc [kinds] đang có trên Home, giữ nguyên vị trí và cỡ.
     * Không tự thêm widget vào Home, nhưng widget người dùng thêm sau này sẽ theo theme này.
     * Trả về số widget đã đổi; 0 nghĩa là Home chưa có widget nào thuộc [kinds].
     */
    suspend fun applyWidgets(
        theme: ThemeItem,
        kinds: Set<WidgetKind>,
        onProgress: (Int) -> Unit = {},
    ): Result<Int>

    /** Tải bộ widget của [theme] để widget thêm sau này dùng; widget đang có trên Home giữ nguyên. */
    suspend fun useForNewWidgets(theme: ThemeItem, onProgress: (Int) -> Unit = {}): Result<Unit>
}
