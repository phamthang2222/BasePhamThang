package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.theme.ThemeCatalog

/** Danh mục theme lấy từ server, có bản lưu trên máy để dùng khi mất mạng. */
internal interface ServerThemeRepository {

    /**
     * Lấy danh mục. Đã tải được trong lần mở app này thì trả lại ngay, trừ khi [forceRefresh].
     * Gọi mạng lỗi thì dùng bản gần nhất đã có; chỉ thất bại khi chưa từng tải được lần nào.
     */
    suspend fun getCatalog(forceRefresh: Boolean = false): Result<ThemeCatalog>
}
