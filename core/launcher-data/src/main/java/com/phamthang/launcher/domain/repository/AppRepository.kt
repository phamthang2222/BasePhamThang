package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.app.LauncherApp
import kotlinx.coroutines.flow.Flow

/** Danh sách app đã cài trên máy. */
interface AppRepository {
    /** Danh sách app mở được: mục Setting của launcher luôn đứng đầu, còn lại sắp theo tên; phát lại mỗi khi cài/gỡ/cập nhật app. */
    fun observeApps(): Flow<List<LauncherApp>>

    /** Package của app mặc định cho gọi điện, tin nhắn, trình duyệt, camera (để xếp Dock lần đầu). */
    suspend fun preferredDockPackages(): List<String>
}

/** Key của các app nên có sẵn trên Dock khi tạo bố cục lần đầu (chỉ lấy app có trong [apps]). */
suspend fun AppRepository.preferredDockKeys(apps: List<LauncherApp>): List<String> =
    preferredDockPackages().mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg }?.key }
