package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import kotlinx.coroutines.flow.SharedFlow

/**
 * Lưu và đọc bố cục màn Home: lưới, vị trí app và widget, Dock.
 * Đây là nơi duy nhất đọc và lưu [HomeLayout], nên mọi chỗ trong launcher luôn thấy cùng một bố cục và cùng một lưới.
 */
interface HomeLayoutRepository {
    /** Phát sự kiện mỗi khi bố cục bị thay đổi từ bên ngoài màn Home (ví dụ thêm widget từ màn Theme). */
    val layoutRevision: SharedFlow<Unit>

    /** Bố cục đã lưu, kèm lưới người dùng đã chọn; Success(null) nếu chưa lưu lần nào. */
    suspend fun load(): Result<HomeLayout?>

    /**
     * Bố cục đã lưu; chưa có thì tạo bố cục mặc định theo lưới đã chọn (chưa ghi xuống bộ nhớ).
     *
     * @param sortedKeys key của các app đang cài, sắp theo tên.
     * @param preferredDock key của các app nên đặt sẵn trên Dock.
     */
    suspend fun loadOrDefault(sortedKeys: List<String>, preferredDock: List<String>): HomeLayout

    /** Ghi đè toàn bộ bố cục đã lưu, kể cả lưới. */
    suspend fun save(layout: HomeLayout): Result<Unit>

    /**
     * Đổi lưới từ ngoài màn Home (màn "Home layout" của app): xếp lại bố cục đã lưu theo [grid] rồi lưu.
     * Màn Home đang mở ngầm cũng tự xếp lại, vì nó theo dõi [LauncherSettingsRepository.settings].
     */
    suspend fun changeGrid(grid: GridSize): Result<Unit>
    /**
     * Thêm một widget từ ngoài màn Home (màn Theme / Widget detail) vào trang [page],
     * lưu vào Room rồi phát [layoutRevision] để màn Home đang mở cập nhật ngay.
     */
    suspend fun addWidget(kind: WidgetKind, size: WidgetSize, page: Int = 0): Result<Unit>
}
