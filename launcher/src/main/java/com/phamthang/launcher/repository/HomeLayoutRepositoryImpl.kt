package com.phamthang.launcher.repository

import com.phamthang.launcher.data.HomeItemDao
import com.phamthang.launcher.data.HomeItemEntity
import com.phamthang.launcher.data.HomeItemEntity.Companion.CONTAINER_DOCK
import com.phamthang.launcher.data.HomeItemEntity.Companion.CONTAINER_LIBRARY_ONLY
import com.phamthang.launcher.data.HomeItemEntity.Companion.CONTAINER_PAGE
import com.phamthang.launcher.model.GridItem
import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.model.LauncherSettings
import com.phamthang.launcher.utils.HomeLayoutReducer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Lưu bố cục trong Room, mỗi app hoặc widget là một dòng [HomeItemEntity].
 * Riêng kích thước lưới nằm trong [LauncherSettingsRepository]; lớp này ghép hai phần lại thành một [HomeLayout].
 */
class HomeLayoutRepositoryImpl @Inject constructor(
    private val dao: HomeItemDao,
    private val settingsRepository: LauncherSettingsRepository,
) : HomeLayoutRepository {

    override suspend fun load(): Result<HomeLayout?> = withContext(Dispatchers.IO) {
        runCatching {
            val items = dao.getAll()
            if (items.isEmpty()) return@runCatching null
            val pages = items.filter { it.container == CONTAINER_PAGE }
                .groupBy { it.page }
                .toSortedMap()
                .values
                .map { page ->
                    page.sortedWith(compareBy({ it.cellY }, { it.cellX }))
                        .map { GridItem(it.componentKey, it.cellX, it.cellY, it.spanX, it.spanY) }
                }
            HomeLayout(
                grid = savedGrid(),
                pages = pages.ifEmpty { listOf(emptyList()) },
                dock = items.filter { it.container == CONTAINER_DOCK }.sortedBy { it.rank }.map { it.componentKey },
                libraryOnly = items.filter { it.container == CONTAINER_LIBRARY_ONLY }.map { it.componentKey }.toSet(),
            )
        }
    }

    override suspend fun loadOrDefault(sortedKeys: List<String>, preferredDock: List<String>): HomeLayout =
        load().getOrNull() ?: HomeLayoutReducer.createDefault(sortedKeys, preferredDock, savedGrid())

    override suspend fun save(layout: HomeLayout): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val gridResult = settingsRepository.setGrid(layout.grid)
            val pageItems = layout.pages.flatMapIndexed { pageIndex, page ->
                page.mapIndexed { rank, item ->
                    HomeItemEntity(
                        componentKey = item.key,
                        container = CONTAINER_PAGE,
                        page = pageIndex,
                        rank = rank,
                        cellX = item.x,
                        cellY = item.y,
                        spanX = item.spanX,
                        spanY = item.spanY,
                    )
                }
            }
            val dockItems = layout.dock.mapIndexed { rank, key -> HomeItemEntity(key, CONTAINER_DOCK, 0, rank) }
            val libraryItems = layout.libraryOnly.mapIndexed { rank, key ->
                HomeItemEntity(key, CONTAINER_LIBRARY_ONLY, 0, rank)
            }
            dao.replaceAll(pageItems + dockItems + libraryItems)
            // Lưu lưới lỗi thì vẫn lưu vị trí icon ở trên, rồi mới báo lỗi.
            gridResult.getOrThrow()
        }
    }

    /** Lưới người dùng đã chọn; chưa chọn hoặc đọc lỗi thì là lưới mặc định. */
    private suspend fun savedGrid(): GridSize = settingsRepository.load().getOrDefault(LauncherSettings()).grid
}
