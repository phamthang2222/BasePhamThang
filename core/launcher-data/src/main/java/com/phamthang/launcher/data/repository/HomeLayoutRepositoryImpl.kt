package com.phamthang.launcher.data.repository

import com.phamthang.launcher.common.IdGenerator
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.common.UuidIdGenerator
import com.phamthang.launcher.data.local.db.HomeItemDao
import com.phamthang.launcher.data.local.db.HomeItemEntity
import com.phamthang.launcher.data.local.db.HomeItemEntity.Companion.CONTAINER_DOCK
import com.phamthang.launcher.data.local.db.HomeItemEntity.Companion.CONTAINER_LIBRARY_ONLY
import com.phamthang.launcher.data.local.db.HomeItemEntity.Companion.CONTAINER_PAGE
import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.domain.logic.HomeLayoutReducer
import com.phamthang.launcher.common.suspendRunCatching
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import com.phamthang.launcher.domain.repository.HomeLayoutRepository
import com.phamthang.launcher.domain.repository.LauncherSettingsRepository

/**
 * Lưu bố cục trong Room, mỗi app hoặc widget là một dòng [HomeItemEntity].
 * Riêng kích thước lưới nằm trong [LauncherSettingsRepository]; lớp này ghép hai phần lại thành một [HomeLayout].
 */
internal class HomeLayoutRepositoryImpl @Inject constructor(
    private val dao: HomeItemDao,
    private val settingsRepository: LauncherSettingsRepository,
    private val themeRepository: LauncherThemeRepository,
    private val idGenerator: IdGenerator = UuidIdGenerator(),
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : HomeLayoutRepository {

    /** Mỗi lúc chỉ một lần đọc hoặc ghi bố cục, để không đọc phải lưới mới kèm vị trí icon cũ. */
    private val mutex = Mutex()

    private val _layoutRevision = MutableSharedFlow<Unit>(replay = 0, extraBufferCapacity = 1)
    override val layoutRevision: SharedFlow<Unit> = _layoutRevision.asSharedFlow()

    override suspend fun load(): Result<HomeLayout?> = withContext(ioDispatcher) {
        suspendRunCatching { mutex.withLock { read() } }
    }

    override suspend fun loadOrDefault(sortedKeys: List<String>, preferredDock: List<String>): HomeLayout =
        load().getOrNull() ?: HomeLayoutReducer.createDefault(
            sortedKeys = sortedKeys,
            preferredDock = preferredDock,
            grid = savedGrid(),
            defaultWidgets = listOf(WidgetKind.WEATHER to WidgetSize.SMALL, WidgetKind.CALENDAR to WidgetSize.SMALL),
        )

    override suspend fun save(layout: HomeLayout): Result<Unit> {
        // Báo lưới mới trước khi chuyển sang luồng nền: cài đặt và bố cục trên màn Home không bao giờ lệch nhau.
        val gridResult = settingsRepository.update { it.copy(grid = layout.grid) }
        return withContext(ioDispatcher) {
            suspendRunCatching {
                mutex.withLock { dao.replaceAll(toRows(layout)) }
                // Lưu lưới lỗi thì vẫn lưu vị trí icon ở trên, rồi mới báo lỗi.
                gridResult.getOrThrow()
            }
        }
    }

    // Rời màn hình ngay sau khi bấm thì vẫn phải xếp lại và lưu xong, nên phần này không huỷ được.
    override suspend fun changeGrid(grid: GridSize): Result<Unit> = withContext(NonCancellable + ioDispatcher) {
        suspendRunCatching {
            mutex.withLock {
                val current = read()
                val gridResult = settingsRepository.update { it.copy(grid = grid) }
                // Chưa có bố cục thì chỉ cần nhớ lưới: lần đầu mở launcher sẽ tạo bố cục theo lưới này.
                if (current != null) dao.replaceAll(toRows(HomeLayoutReducer.changeGrid(current, grid)))
                gridResult.getOrThrow()
            }
        }
    }

    override suspend fun addWidget(kind: WidgetKind, size: WidgetSize, page: Int): Result<Unit> =
        withContext(NonCancellable + ioDispatcher) {
            suspendRunCatching {
                val key = HomeWidget.createKey(kind, idGenerator.newId().take(WIDGET_ID_LENGTH))
                // Gán theme trước để widget hiện ra là đúng giao diện ngay; lỗi thì widget dùng giao diện gốc.
                themeRepository.assignThemeToNewWidget(key)
                mutex.withLock {
                    val grid = savedGrid()
                    val base = read() ?: HomeLayout(grid = grid)
                    val next = HomeLayoutReducer.addWidget(base, key, size.spanX(grid), size.spanY(), page)
                    dao.replaceAll(toRows(next))
                }
                _layoutRevision.tryEmit(Unit)
                Unit
            }
        }

    /** Đọc các dòng trong Room thành [HomeLayout]; null nếu chưa có dòng nào. */
    private suspend fun read(): HomeLayout? {
        val items = dao.getAll()
        if (items.isEmpty()) return null
        val pages = items.filter { it.container == CONTAINER_PAGE }
            .groupBy { it.page }
            .toSortedMap()
            .values
            .map { page ->
                page.sortedWith(compareBy({ it.cellY }, { it.cellX }))
                    .map { GridItem(it.componentKey, it.cellX, it.cellY, it.spanX, it.spanY) }
            }
        return HomeLayout(
            grid = savedGrid(),
            pages = pages.ifEmpty { listOf(emptyList()) },
            dock = items.filter { it.container == CONTAINER_DOCK }.sortedBy { it.rank }.map { it.componentKey },
            libraryOnly = items.filter { it.container == CONTAINER_LIBRARY_ONLY }.map { it.componentKey }.toSet(),
        )
    }

    /** Đổi [layout] thành các dòng để ghi vào Room. */
    private fun toRows(layout: HomeLayout): List<HomeItemEntity> {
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
        return pageItems + dockItems + libraryItems
    }

    /** Lưới người dùng đã chọn; chưa chọn thì là lưới mặc định. */
    private suspend fun savedGrid(): GridSize = settingsRepository.settings.first().grid

    private companion object {
        const val WIDGET_ID_LENGTH = 8
    }
}
