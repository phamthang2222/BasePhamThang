package com.phamthang.launcher.domain.repository

import kotlinx.coroutines.flow.StateFlow

/**
 * Lưu trữ và phát trực tiếp các tên ứng dụng tuỳ chỉnh do người dùng đặt.
 * Màn Home, Dock, Thư viện, Tìm kiếm, Ứng dụng ẩn và Change App Name đều dùng chung repository này.
 */
interface CustomAppNameRepository {
    /** Map từ `appKey` ("package/activity") sang tên tuỳ chỉnh đang có hiệu lực. */
    val customNames: StateFlow<Map<String, String>>

    /**
     * Đặt tên mới cho [appKey]. Sau khi cắt khoảng trắng, nếu tên rỗng hoặc trùng [originalLabel]
     * thì xoá ghi đè để app quay về tên gốc.
     */
    suspend fun rename(appKey: String, newName: String, originalLabel: String): Result<Unit>

    /** Đặt lại tên gốc cho [appKey]. */
    suspend fun reset(appKey: String): Result<Unit>

    /** Đặt lại toàn bộ tên tuỳ chỉnh về mặc định. */
    suspend fun resetAll(): Result<Unit>

    /** True nếu đang có ít nhất một tên ứng dụng tuỳ chỉnh. */
    fun hasCustomNames(): Boolean = customNames.value.isNotEmpty()

    companion object {
        const val MAX_NAME_LENGTH = 20

        /**
         * Chuẩn hoá tên ứng dụng tuỳ chỉnh: cắt khoảng trắng đầu/cuối và giới hạn [MAX_NAME_LENGTH].
         * Trả về `null` nếu kết quả rỗng hoặc trùng [originalLabel] (không cần lưu ghi đè).
         */
        fun normalizeOverride(newName: String, originalLabel: String): String? {
            val trimmed = newName.trim()
            if (trimmed.isEmpty() || trimmed == originalLabel) return null
            val capped = trimmed.take(MAX_NAME_LENGTH).trim()
            return capped.takeIf { it.isNotEmpty() && it != originalLabel }
        }

        /** Trả về tên hiển thị hiệu lực của app dựa trên map ghi đè và tên gốc. */
        fun resolveLabel(
            appKey: String,
            originalLabel: String,
            overrides: Map<String, String>,
        ): String = overrides[appKey] ?: originalLabel
    }
}
