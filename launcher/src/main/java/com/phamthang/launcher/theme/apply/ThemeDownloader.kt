package com.phamthang.launcher.theme.apply

import com.phamthang.launcher.data.theme.ThemeApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

/** Một phần cần tải: mọi ảnh trong [files] (tên file -> link) vào thư mục [dir]. */
data class DownloadGroup(val dir: File, val files: Map<String, String>)

/** Không tải được ảnh của theme (mất mạng, server lỗi, thiếu ảnh hoặc hết bộ nhớ). */
class ThemeDownloadException(cause: Throwable) : IOException(cause)

/** Tải ảnh theme về bộ nhớ app. Phần nào tải đủ ảnh thì thư mục của phần đó mới xuất hiện. */
class ThemeDownloader @Inject constructor(private val api: ThemeApi) {

    /**
     * Tải các phần còn thiếu trong [groups], bỏ qua phần đã có đủ. Lỗi một ảnh là lỗi cả lần tải.
     * [onProgress] nhận phần trăm từ 0 tới 100 và có thể được gọi từ luồng nền.
     */
    suspend fun download(groups: List<DownloadGroup>, onProgress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        val missing = groups.filterNot { it.isComplete() }
        val total = missing.sumOf { it.files.size }
        val done = AtomicInteger()
        onProgress(if (total == 0) PERCENT_MAX else 0)
        try {
            missing.forEach { group ->
                downloadGroup(group) { onProgress(done.incrementAndGet() * PERCENT_MAX / total) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw ThemeDownloadException(e)
        }
    }

    private fun DownloadGroup.isComplete(): Boolean = files.keys.all { File(dir, it).isFile }

    /** Tải vào thư mục tạm rồi mới đổi tên, để app bị tắt giữa chừng không để lại bộ ảnh thiếu. */
    private suspend fun downloadGroup(group: DownloadGroup, onFileDone: () -> Unit) {
        val temp = File(group.dir.path + TEMP_SUFFIX)
        temp.deleteRecursively()
        if (!temp.mkdirs()) throw IOException("Cannot create $temp")
        try {
            val gate = Semaphore(PARALLEL_DOWNLOADS)
            coroutineScope {
                group.files.map { (name, url) ->
                    async {
                        gate.withPermit { downloadWithRetry(url, File(temp, name)) }
                        onFileDone()
                    }
                }.awaitAll()
            }
            group.dir.deleteRecursively()
            if (!temp.renameTo(group.dir)) throw IOException("Cannot move $temp")
        } finally {
            temp.deleteRecursively()
        }
    }

    /** Mạng chập chờn thì thử lại một lần trước khi báo lỗi. */
    private suspend fun downloadWithRetry(url: String, target: File) {
        try {
            downloadFile(url, target)
        } catch (_: IOException) {
            coroutineContext.ensureActive()
            downloadFile(url, target)
        }
    }

    private suspend fun downloadFile(url: String, target: File) {
        api.downloadImage(url).use { body ->
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                }
            }
        }
        // Server lỗi đôi khi trả về trang HTML với mã 200.
        if (!isImage(target)) throw IOException("Not an image: $url")
    }

    /** Nhận ra ảnh WebP, PNG hoặc JPEG theo các byte đầu file. */
    private fun isImage(file: File): Boolean {
        val header = ByteArray(HEADER_SIZE)
        val count = file.inputStream().use { it.read(header) }
        if (count < HEADER_SIZE) return false
        val text = String(header, Charsets.ISO_8859_1)
        return (text.startsWith("RIFF") && text.endsWith("WEBP")) ||
            text.startsWith("\u0089PNG") ||
            text.startsWith("\u00FF\u00D8\u00FF")
    }

    private companion object {
        const val TEMP_SUFFIX = ".tmp"
        const val PARALLEL_DOWNLOADS = 5
        const val BUFFER_SIZE = 16 * 1024
        const val HEADER_SIZE = 12
        const val PERCENT_MAX = 100
    }
}
