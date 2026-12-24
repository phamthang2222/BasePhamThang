package com.phamthang.launcher.data.repository

import com.phamthang.launcher.domain.repository.ServerThemeRepository
import com.phamthang.launcher.domain.model.theme.ThemeCatalog
import com.phamthang.launcher.domain.model.theme.ThemeItem
import javax.inject.Inject
import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.repository.ThemeCatalogRepository

/** Ghép [BundledTheme] vào danh mục của [ServerThemeRepository]. */
internal class ThemeCatalogRepositoryImpl @Inject constructor(
    private val serverRepository: ServerThemeRepository,
) : ThemeCatalogRepository {

    /** Danh mục đang hiện trên màn Theme, để mở chi tiết ngay mà không phải chờ gọi lại server. */
    @Volatile
    private var latest: ThemeCatalog? = null

    override suspend fun getCatalog(forceRefresh: Boolean): Result<ThemeCatalog> =
        serverRepository.getCatalog(forceRefresh).map { server ->
            val catalog = server.copy(
                themes = listOf(BundledTheme.item) + server.themes.filter { it.id != BundledTheme.ID },
            )
            latest = catalog
            catalog
        }

    override suspend fun getTheme(id: String): Result<ThemeItem> {
        if (id == BundledTheme.ID) return Result.success(BundledTheme.item)
        latest?.themes?.firstOrNull { it.id == id }?.let { return Result.success(it) }
        return getCatalog().mapCatching { catalog ->
            catalog.themes.firstOrNull { it.id == id } ?: throw NoSuchElementException("Theme not found: $id")
        }
    }
}
