package com.phamthang.launcher.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Danh sách app người dùng đã ẩn khỏi màn Home, Thư viện và tìm kiếm.
 * Màn Home và màn "Hidden apps" của app dùng chung repository này, nên đổi ở một nơi thì nơi kia thấy ngay.
 */
interface HiddenAppsRepository {
    /** Key của các app đang ẩn, phát lại mỗi khi thay đổi. Có thể gồm cả app đã gỡ khỏi máy. */
    val hiddenKeys: Flow<Set<String>>

    /** Ẩn app có [key]. */
    suspend fun hide(key: String): Result<Unit>

    /** Hiện lại app có [key]. */
    suspend fun unhide(key: String): Result<Unit>
}
