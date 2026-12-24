package com.phamthang.launcher.domain.repository

/** Tái tạo ảnh nền mờ khi hình nền hoặc kích thước màn hình thay đổi. */
interface BackdropRefresher {
    suspend fun refresh(screenWidth: Int, screenHeight: Int)
}
