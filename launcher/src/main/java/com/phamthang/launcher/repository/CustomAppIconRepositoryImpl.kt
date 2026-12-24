package com.phamthang.launcher.repository

import android.content.Context
import android.content.SharedPreferences
import com.phamthang.launcher.theme.BundledTheme
import com.phamthang.launcher.theme.IconChoice
import com.phamthang.launcher.theme.apply.DownloadGroup
import com.phamthang.launcher.theme.apply.ThemeDownloader
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lưu lựa chọn trong SharedPreferences (`launcher_custom_app_icons`), ảnh trong bộ nhớ riêng của app.
 * Mỗi app giữ một bản ảnh riêng, nên đổi theme hay dọn ảnh theme không làm mất icon đã chọn.
 */
@Singleton
class CustomAppIconRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloader: ThemeDownloader,
) : CustomAppIconRepository {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val root = File(context.filesDir, ICONS_DIR)
    private val writeMutex = Mutex()

    private val _customIcons = MutableStateFlow(readAll())
    override val customIcons: StateFlow<Map<String, String>> = _customIcons.asStateFlow()

    override fun iconFile(iconId: String): File = File(File(root, iconId), IMAGE_FILE)

    override suspend fun setIcon(appKey: String, choice: IconChoice, onProgress: (Int) -> Unit): Result<Unit> {
        val iconId = UUID.randomUUID().toString()
        return try {
            fetch(choice.url, iconId, onProgress)
            update { it + (appKey to iconId) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            discard(iconId)
            throw e
        } catch (e: Exception) {
            discard(iconId)
            Result.failure(e)
        }
    }

    override suspend fun reset(appKey: String): Result<Unit> = runCatching { update { it - appKey } }

    override suspend fun resetAll(): Result<Unit> = runCatching { update { emptyMap() } }

    /** Lấy ảnh về thư mục của [iconId]: theme có sẵn thì chép từ assets, theme server thì tải. */
    private suspend fun fetch(url: String, iconId: String, onProgress: (Int) -> Unit) {
        if (url.startsWith(BundledTheme.ASSET_URL)) {
            withContext(Dispatchers.IO) {
                val target = iconFile(iconId)
                if (target.parentFile?.mkdirs() != true) throw IOException("Cannot create $target")
                context.assets.open(url.removePrefix(BundledTheme.ASSET_URL)).use { input ->
                    target.outputStream().use(input::copyTo)
                }
            }
        } else {
            downloader.download(listOf(DownloadGroup(File(root, iconId), mapOf(IMAGE_FILE to url))), onProgress)
        }
    }

    /** Ghi lựa chọn mới xuống máy, báo cho màn hình, rồi xoá ảnh không còn app nào dùng. */
    private suspend fun update(transform: (Map<String, String>) -> Map<String, String>) =
        withContext(NonCancellable + Dispatchers.IO) {
            writeMutex.withLock {
                val current = _customIcons.value
                val next = transform(current)
                if (next == current) return@withLock
                val editor = prefs.edit().clear()
                next.forEach { (key, iconId) -> editor.putString(key, iconId) }
                if (!editor.commit()) throw IOException("Cannot save custom app icons")
                _customIcons.value = next
                (current.values - next.values.toSet()).forEach { File(root, it).deleteRecursively() }
            }
        }

    /** Xoá ảnh tải dở, trừ khi app đã kịp chuyển sang dùng nó. */
    private suspend fun discard(iconId: String) = withContext(NonCancellable + Dispatchers.IO) {
        if (iconId !in _customIcons.value.values) File(root, iconId).deleteRecursively()
    }

    /** Bỏ qua mục mà ảnh không còn trên máy; app đó trở về icon mặc định. */
    private fun readAll(): Map<String, String> = prefs.all.mapNotNull { (key, value) ->
        (value as? String)?.takeIf { iconFile(it).isFile }?.let { key to it }
    }.toMap()

    private companion object {
        const val PREFS_NAME = "launcher_custom_app_icons"
        const val ICONS_DIR = "theme/custom_icons"
        const val IMAGE_FILE = "icon"
    }
}
