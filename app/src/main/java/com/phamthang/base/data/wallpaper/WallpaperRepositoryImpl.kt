package com.phamthang.base.data.wallpaper

import com.phamthang.base.data.resultOf
import com.phamthang.base.domain.wallpaper.Wallpaper
import com.phamthang.base.domain.wallpaper.WallpaperRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class WallpaperRepositoryImpl @Inject constructor(
    private val api: WallpaperApi,
    private val dao: WallpaperDao
) : WallpaperRepository {

    override fun observeAll(): Flow<List<Wallpaper>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeCategory(category: String): Flow<List<Wallpaper>> =
        dao.observeCategory(category).map { entities -> entities.map { it.toDomain() } }

    override suspend fun refresh(): Result<Unit> = resultOf {
        val fromServer = api.getAll()
        val saved = dao.getAll().associateBy { it.id }
        dao.insertAll(fromServer.mapNotNull { dto -> dto.toEntity(saved = dto.id?.let(saved::get)) })
    }

    override suspend fun save(wallpaper: Wallpaper): Result<Unit> = resultOf {
        dao.insert(wallpaper.toEntity())
    }

    override suspend fun setRewarded(id: Int, isRewarded: Boolean): Result<Unit> = resultOf {
        dao.setRewarded(id, isRewarded)
    }

    override suspend fun unlockCategory(category: String): Result<Unit> = resultOf {
        dao.unlockCategory(category)
    }
}
