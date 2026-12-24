package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.theme.IconChoice
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Icon người dùng tự chọn cho từng app. Icon tự chọn được ưu tiên hơn bộ icon của theme đang dùng,
 * và hiện ở mọi nơi dùng `IconProvider`: Home, Dock, Thư viện, tìm kiếm, các màn cài đặt.
 */
interface CustomAppIconRepository {

    /** Map từ `appKey` ("package/activity") sang mã của ảnh đã lưu; đổi icon thì mã cũng đổi. */
    val customIcons: StateFlow<Map<String, String>>

    /** Chờ lần đọc SharedPreferences và kiểm tra file ảnh đầu tiên hoàn tất. */
    suspend fun awaitLoaded() = Unit

    /** File ảnh ứng với mã [iconId] trong [customIcons]. */
    fun iconFile(iconId: String): File

    /** Tải ảnh của [choice] về máy, tải xong mới đổi icon của [appKey]. Lỗi thì icon giữ nguyên. */
    suspend fun setIcon(appKey: String, choice: IconChoice, onProgress: (Int) -> Unit = {}): Result<Unit>

    /** Bỏ icon tự chọn của [appKey]. */
    suspend fun reset(appKey: String): Result<Unit>

    /** Bỏ icon tự chọn của mọi app. */
    suspend fun resetAll(): Result<Unit>
}
