package com.phamthang.launcher.domain.repository

import android.net.Uri
import kotlinx.coroutines.flow.StateFlow

/**
 * Lưu trữ cục bộ cho widget: đường dẫn ảnh của widget Ảnh (copy vào bộ nhớ trong để không mất quyền URI)
 * và danh sách key các app mở gần đây cho widget Gợi ý ứng dụng.
 */
interface WidgetPrefsRepository {
    val photoUris: StateFlow<Map<String, String>>
    val recentAppKeys: StateFlow<List<String>>

    suspend fun awaitLoaded() = Unit
    suspend fun getPhotoUris(): Map<String, String>
    suspend fun getRecentAppKeys(): List<String>
    suspend fun saveWidgetPhoto(widgetKey: String, uri: Uri): String?
    suspend fun removePhoto(widgetKey: String)
    suspend fun recordAppLaunch(appKey: String)
}
