package com.phamthang.launcher.repository

import com.phamthang.launcher.model.LauncherApp
import kotlinx.coroutines.flow.Flow

interface AppRepository {
    /** Danh sách app mở được, sắp theo tên; phát lại mỗi khi cài/gỡ/cập nhật app. */
    fun observeApps(): Flow<List<LauncherApp>>

    /** Package của app mặc định cho gọi điện, tin nhắn, trình duyệt, camera (để xếp Dock lần đầu). */
    suspend fun preferredDockPackages(): List<String>
}
