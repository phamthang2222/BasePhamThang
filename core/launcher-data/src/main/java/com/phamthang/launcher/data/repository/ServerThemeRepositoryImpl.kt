package com.phamthang.launcher.data.repository

import com.phamthang.launcher.data.remote.theme.ThemeApi
import com.phamthang.launcher.data.local.file.ThemeJsonCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import com.phamthang.launcher.data.mapper.ThemeMapper
import com.phamthang.launcher.domain.model.theme.ThemeCatalog
import com.phamthang.launcher.domain.repository.ServerThemeRepository

/** Gọi [ThemeApi], lưu bản tốt gần nhất vào [ThemeJsonCache] và quay về bản đó khi mạng lỗi. */
internal class ServerThemeRepositoryImpl @Inject constructor(
    private val api: ThemeApi,
    private val cache: ThemeJsonCache,
) : ServerThemeRepository {

    /** Nhiều tab cùng hỏi một lúc thì chỉ gọi mạng một lần. */
    private val mutex = Mutex()

    /** Danh mục tải từ server trong lần mở app này; bản đọc từ máy không gán vào đây để lần sau còn thử mạng lại. */
    private var fetched: ThemeCatalog? = null

    override suspend fun getCatalog(forceRefresh: Boolean): Result<ThemeCatalog> = mutex.withLock {
        val current = fetched
        if (current != null && !forceRefresh) return@withLock Result.success(current)
        withContext(Dispatchers.IO) {
            try {
                Result.success(fetch())
            } catch (e: CancellationException) {
                // Màn hình đóng giữa chừng: để coroutine dừng, không coi là lỗi mạng.
                throw e
            } catch (e: Exception) {
                (current ?: readCached())?.let { Result.success(it) } ?: Result.failure(e)
            }
        }
    }

    /** Tải từ server. Danh sách không có theme hợp lệ nào được coi là lỗi, để không ghi đè bản tốt đã lưu. */
    private suspend fun fetch(): ThemeCatalog {
        val categories = api.getThemes()
        val catalog = ThemeMapper.toCatalog(categories)
        if (catalog.themes.isEmpty()) throw IOException("Server returned no valid theme")
        // Không lưu được (ví dụ hết bộ nhớ) thì vẫn dùng bản vừa tải.
        cache.write(categories)
        fetched = catalog
        return catalog
    }

    private fun readCached(): ThemeCatalog? =
        ThemeMapper.toCatalog(cache.read()).takeIf { it.themes.isNotEmpty() }
}
