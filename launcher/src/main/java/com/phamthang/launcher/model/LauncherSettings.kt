package com.phamthang.launcher.model

/** Tuỳ chọn hiển thị người dùng chọn trong Chỉnh sửa. */
data class LauncherSettings(
    val grid: GridSize = GridSize.DEFAULT,
    val transition: PageTransition = PageTransition.DEFAULT,
)
