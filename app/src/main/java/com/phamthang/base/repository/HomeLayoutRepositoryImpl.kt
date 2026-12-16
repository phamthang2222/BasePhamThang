package com.phamthang.base.repository

import com.phamthang.base.model.HomeLayout
import com.phamthang.base.room_database.launcher.HomeItemDao
import com.phamthang.base.room_database.launcher.HomeItemEntity
import com.phamthang.base.room_database.launcher.HomeItemEntity.Companion.CONTAINER_DOCK
import com.phamthang.base.room_database.launcher.HomeItemEntity.Companion.CONTAINER_LIBRARY_ONLY
import com.phamthang.base.room_database.launcher.HomeItemEntity.Companion.CONTAINER_PAGE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class HomeLayoutRepositoryImpl @Inject constructor(
    private val dao: HomeItemDao,
) : HomeLayoutRepository {

    override suspend fun load(): Result<HomeLayout?> = withContext(Dispatchers.IO) {
        runCatching {
            val items = dao.getAll()
            if (items.isEmpty()) return@runCatching null
            val pages = items.filter { it.container == CONTAINER_PAGE }
                .groupBy { it.page }
                .toSortedMap()
                .values
                .map { page -> page.sortedBy { it.rank }.map { it.componentKey } }
            HomeLayout(
                pages = pages.ifEmpty { listOf(emptyList()) },
                dock = items.filter { it.container == CONTAINER_DOCK }.sortedBy { it.rank }.map { it.componentKey },
                libraryOnly = items.filter { it.container == CONTAINER_LIBRARY_ONLY }.map { it.componentKey }.toSet(),
            )
        }
    }

    override suspend fun save(layout: HomeLayout): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val pageItems = layout.pages.flatMapIndexed { pageIndex, page ->
                page.mapIndexed { rank, key -> HomeItemEntity(key, CONTAINER_PAGE, pageIndex, rank) }
            }
            val dockItems = layout.dock.mapIndexed { rank, key -> HomeItemEntity(key, CONTAINER_DOCK, 0, rank) }
            val libraryItems = layout.libraryOnly.mapIndexed { rank, key ->
                HomeItemEntity(key, CONTAINER_LIBRARY_ONLY, 0, rank)
            }
            dao.replaceAll(pageItems + dockItems + libraryItems)
        }
    }
}
