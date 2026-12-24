package com.phamthang.launcher.theme

import com.phamthang.launcher.theme.server.ServerThemeRepository
import com.phamthang.launcher.theme.server.ThemeCatalog
import com.phamthang.launcher.theme.server.ThemeItem
import javax.inject.Inject
import javax.inject.Singleton

/** Ghép [BundledTheme] vào danh mục của [ServerThemeRepository]. */
@Singleton
class ThemeCatalogRepositoryImpl @Inject constructor(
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
