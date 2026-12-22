package com.phamthang.launcher.repository

import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.model.LauncherSettings
import com.phamthang.launcher.model.PageTransition

/** Tuỳ chọn hiển thị của launcher: lưới và hiệu ứng chuyển trang. */
interface LauncherSettingsRepository {
    /** Tuỳ chọn đã lưu; mục chưa chọn thì là giá trị mặc định. */
    suspend fun load(): Result<LauncherSettings>

    /** Lưu kích thước lưới. Màn Home không gọi thẳng hàm này mà lưu qua [HomeLayoutRepository.save]. */
    suspend fun setGrid(grid: GridSize): Result<Unit>

    /** Lưu hiệu ứng chuyển trang. */
    suspend fun setTransition(transition: PageTransition): Result<Unit>
}
