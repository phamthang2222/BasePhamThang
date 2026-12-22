package com.phamthang.launcher.repository

import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.model.HomeLayout

/**
 * Lưu và đọc bố cục màn Home: lưới, vị trí app và widget, Dock.
 * Đây là nơi duy nhất đọc và lưu [HomeLayout], nên mọi chỗ trong launcher luôn thấy cùng một bố cục và cùng một lưới.
 */
interface HomeLayoutRepository {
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
}
