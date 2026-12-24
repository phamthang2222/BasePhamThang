package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.home.LauncherSettings
import kotlinx.coroutines.flow.Flow

/**
 * Tuỳ chọn hiển thị của launcher. Màn Home và màn "Home layout" của app dùng chung một repository này,
 * nên đổi ở một nơi thì nơi kia thấy ngay.
 */
interface LauncherSettingsRepository {
    /** Tuỳ chọn hiện tại, rồi mỗi lần có thay đổi; mục chưa chọn thì là giá trị mặc định. */
    val settings: Flow<LauncherSettings>

    /**
     * Đổi tuỳ chọn: [settings] có giá trị mới ngay, sau đó mới ghi xuống bộ nhớ.
     * Muốn đổi lưới thì dùng [HomeLayoutRepository.changeGrid], vì icon cũng phải xếp lại theo lưới mới.
     */
    suspend fun update(transform: (LauncherSettings) -> LauncherSettings): Result<Unit>
}
