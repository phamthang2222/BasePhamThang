package com.phamthang.launcher.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.phamthang.launcher.common.ApplicationScope
import com.phamthang.launcher.common.IdGenerator
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.model.theme.IconChoice
import com.phamthang.launcher.data.remote.theme.DownloadGroup
import com.phamthang.launcher.data.remote.theme.ThemeDownloader
import com.phamthang.launcher.common.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import com.phamthang.launcher.domain.repository.CustomAppIconRepository

/**
 * Lưu lựa chọn trong SharedPreferences (`launcher_custom_app_icons`), ảnh trong bộ nhớ riêng của app.
 * Mỗi app giữ một bản ảnh riêng, nên đổi theme hay dọn ảnh theme không làm mất icon đã chọn.
 */
internal class CustomAppIconRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloader: ThemeDownloader,
    private val idGenerator: IdGenerator,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CustomAppIconRepository {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val root: File by lazy { File(context.filesDir, ICONS_DIR) }
    private val stateMutex = Mutex()

    @Volatile
    private var isLoaded = false

    private val _customIcons = MutableStateFlow<Map<String, String>>(emptyMap())
    override val customIcons: StateFlow<Map<String, String>> = _customIcons.asStateFlow()

    init {
        applicationScope.launch(ioDispatcher) { ensureLoaded() }
    }

    override suspend fun awaitLoaded() = ensureLoaded()

    override fun iconFile(iconId: String): File = File(File(root, iconId), IMAGE_FILE)

    override suspend fun setIcon(appKey: String, choice: IconChoice, onProgress: (Int) -> Unit): Result<Unit> {
        val iconId = idGenerator.newId()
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

    override suspend fun reset(appKey: String): Result<Unit> = suspendRunCatching { update { it - appKey } }

    override suspend fun resetAll(): Result<Unit> = suspendRunCatching { update { emptyMap() } }

    private suspend fun ensureLoaded() {
        if (isLoaded) return
        withContext(ioDispatcher) {
            stateMutex.withLock { ensureLoadedLocked() }
        }
    }

    private fun ensureLoadedLocked() {
        if (isLoaded) return
        _customIcons.value = runCatching { readAll() }.getOrDefault(emptyMap())
        isLoaded = true
    }

    /** Lấy ảnh về thư mục của [iconId]: theme có sẵn thì chép từ assets, theme server thì tải. */
    private suspend fun fetch(url: String, iconId: String, onProgress: (Int) -> Unit) {
        if (url.startsWith(BundledTheme.ASSET_URL)) {
            withContext(ioDispatcher) {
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
        withContext(NonCancellable + ioDispatcher) {
            stateMutex.withLock {
                ensureLoadedLocked()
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
    private suspend fun discard(iconId: String) = withContext(NonCancellable + ioDispatcher) {
        stateMutex.withLock {
            if (iconId !in _customIcons.value.values) File(root, iconId).deleteRecursively()
        }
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
