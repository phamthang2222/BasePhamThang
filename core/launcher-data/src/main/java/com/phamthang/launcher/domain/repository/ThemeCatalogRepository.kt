package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.theme.ThemeCatalog
import com.phamthang.launcher.domain.model.theme.ThemeItem

/** Danh mục cho màn Theme: [BundledTheme] đứng đầu, sau đó là các theme lấy từ server. */
interface ThemeCatalogRepository {

    /** Thất bại khi không gọi được server và cũng chưa có bản lưu nào. [forceRefresh] để tải lại. */
    suspend fun getCatalog(forceRefresh: Boolean = false): Result<ThemeCatalog>

    /** Tìm theme theo [id] cho màn chi tiết; thất bại nếu không có theme đó. */
    suspend fun getTheme(id: String): Result<ThemeItem>
}
