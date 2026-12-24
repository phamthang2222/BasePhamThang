package com.phamthang.launcher.domain.usecase

import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.HomeLayoutRepository
import com.phamthang.launcher.domain.repository.preferredDockKeys
import com.phamthang.launcher.domain.logic.HomeLayoutReducer
import kotlinx.coroutines.flow.SharedFlow
import javax.inject.Inject

/** Điều phối tải lần đầu, đồng bộ app mới/đã gỡ, đổi lưới, auto-arrange và đọc lại bố cục từ bên ngoài. */
class SyncHomeLayoutUseCase @Inject constructor(
    private val layoutRepository: HomeLayoutRepository,
    private val appRepository: AppRepository,
) {
    val layoutRevision: SharedFlow<Unit> get() = layoutRepository.layoutRevision

    /** Đọc bố cục đã lưu hoặc tạo mặc định, sau đó khớp với [apps], [targetGrid] và [autoArrange]. */
    suspend fun loadInitial(
        apps: List<LauncherApp>,
        targetGrid: GridSize,
        autoArrange: Boolean,
    ): HomeLayout {
        val saved = layoutRepository.loadOrDefault(
            sortedKeys = apps.map { it.key },
            preferredDock = appRepository.preferredDockKeys(apps),
        )
        return sync(changeGrid(saved, targetGrid, autoArrange = false), apps, autoArrange)
    }

    /** Đọc lại bố cục khi thay đổi từ bên ngoài (ví dụ màn Theme thêm widget). */
    suspend fun reloadFromExternalChange(
        apps: List<LauncherApp>,
        autoArrange: Boolean,
    ): HomeLayout? {
        val saved = layoutRepository.load().getOrNull() ?: return null
        return sync(saved, apps, autoArrange)
    }

    /**
     * Khớp [layout] với danh sách [apps] đang có: đảm bảo mục Setting có ở ô đầu nếu thiếu,
     * rồi thêm app mới / bỏ app đã gỡ và áp dụng [autoArrange].
     */
    fun sync(layout: HomeLayout, apps: List<LauncherApp>, autoArrange: Boolean): HomeLayout {
        val settingsKey = apps.firstOrNull { it.isLauncherSettings }?.key
        val base = if (settingsKey == null) layout else HomeLayoutReducer.addFirstIfMissing(layout, settingsKey)
        val reconciled = HomeLayoutReducer.reconcile(base, apps.map { it.key })
        return arrange(reconciled, autoArrange)
    }

    fun changeGrid(layout: HomeLayout, grid: GridSize, autoArrange: Boolean): HomeLayout =
        arrange(HomeLayoutReducer.changeGrid(layout, grid), autoArrange)

    fun autoArrange(layout: HomeLayout): HomeLayout = HomeLayoutReducer.autoArrange(layout)

    fun arrange(layout: HomeLayout, autoArrange: Boolean): HomeLayout =
        if (autoArrange) HomeLayoutReducer.autoArrange(layout) else layout

    suspend fun save(layout: HomeLayout): Result<Unit> = layoutRepository.save(layout)
}
