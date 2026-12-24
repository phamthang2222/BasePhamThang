package com.phamthang.launcher.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.phamthang.launcher.common.ApplicationScope
import com.phamthang.launcher.common.Clock
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.common.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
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
import org.json.JSONArray
import java.io.File
import javax.inject.Inject
import com.phamthang.launcher.domain.repository.WidgetPrefsRepository

/**
 * Lưu trữ cục bộ cho widget: đường dẫn ảnh của widget Ảnh (copy vào bộ nhớ trong để không mất quyền URI)
 * và danh sách key các app mở gần đây cho widget Gợi ý ứng dụng.
 */
internal class WidgetPrefsRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val clock: Clock,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : WidgetPrefsRepository {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val stateMutex = Mutex()

    @Volatile
    private var isLoaded = false

    private val _photoUris = MutableStateFlow<Map<String, String>>(emptyMap())
    override val photoUris: StateFlow<Map<String, String>> = _photoUris.asStateFlow()

    private val _recentAppKeys = MutableStateFlow<List<String>>(emptyList())
    override val recentAppKeys: StateFlow<List<String>> = _recentAppKeys.asStateFlow()

    init {
        applicationScope.launch(ioDispatcher) { ensureLoaded() }
    }

    override suspend fun awaitLoaded() = ensureLoaded()

    override suspend fun getPhotoUris(): Map<String, String> {
        ensureLoaded()
        return _photoUris.value
    }

    override suspend fun getRecentAppKeys(): List<String> {
        ensureLoaded()
        return _recentAppKeys.value
    }

    override suspend fun saveWidgetPhoto(widgetKey: String, uri: Uri): String? =
        withContext(ioDispatcher) {
            var target: File? = null
            suspendRunCatching {
                val dir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
                val safeKey = widgetKey.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val copied = File(dir, "${safeKey}_${clock.nowMillis()}.jpg")
                target = copied
                context.contentResolver.openInputStream(uri)?.use { input ->
                    copied.outputStream().use { output -> input.copyTo(output) }
                } ?: return@suspendRunCatching null
                val path = copied.absolutePath
                val prefKey = PHOTO_KEY_PREFIX + widgetKey
                val oldPath = withContext(NonCancellable) {
                    stateMutex.withLock {
                        ensureLoadedLocked()
                        val previous = _photoUris.value[widgetKey] ?: prefs.getString(prefKey, null)
                        if (!prefs.edit().putString(prefKey, path).commit()) {
                            runCatching { copied.delete() }
                            return@withLock null
                        }
                        _photoUris.value = _photoUris.value + (widgetKey to path)
                        previous to true
                    }
                } ?: return@suspendRunCatching null
                val previous = oldPath.first
                if (previous != null && previous != path) {
                    runCatching { File(previous).delete() }
                }
                path
            }.onFailure {
                target?.let { file -> runCatching { file.delete() } }
            }.getOrNull()
        }

    override suspend fun removePhoto(widgetKey: String) {
        withContext(NonCancellable + ioDispatcher) {
            stateMutex.withLock {
                ensureLoadedLocked()
                val prefKey = PHOTO_KEY_PREFIX + widgetKey
                val path = _photoUris.value[widgetKey] ?: prefs.getString(prefKey, null)
                if (path != null) {
                    runCatching { File(path).delete() }
                }
                prefs.edit().remove(prefKey).commit()
                _photoUris.value = _photoUris.value - widgetKey
            }
        }
    }

    override suspend fun recordAppLaunch(appKey: String) {
        withContext(NonCancellable + ioDispatcher) {
            stateMutex.withLock {
                ensureLoadedLocked()
                val updated = buildList {
                    add(appKey)
                    _recentAppKeys.value.forEach { key ->
                        if (key != appKey && size < MAX_RECENT_APPS) add(key)
                    }
                }
                val array = JSONArray()
                updated.forEach { array.put(it) }
                if (prefs.edit().putString(KEY_RECENT_APPS, array.toString()).commit()) {
                    _recentAppKeys.value = updated
                }
            }
        }
    }

    private suspend fun ensureLoaded() {
        if (isLoaded) return
        withContext(ioDispatcher) {
            stateMutex.withLock { ensureLoadedLocked() }
        }
    }

    private fun ensureLoadedLocked() {
        if (isLoaded) return
        _photoUris.value = readPhotoUris()
        _recentAppKeys.value = readRecentAppKeys()
        isLoaded = true
    }

    private fun readPhotoUris(): Map<String, String> = runCatching {
        buildMap {
            prefs.all.forEach { (prefKey, value) ->
                if (prefKey.startsWith(PHOTO_KEY_PREFIX)) {
                    val path = value as? String ?: return@forEach
                    if (File(path).exists()) {
                        put(prefKey.removePrefix(PHOTO_KEY_PREFIX), path)
                    }
                }
            }
        }
    }.getOrDefault(emptyMap())

    private fun readRecentAppKeys(): List<String> {
        val raw = prefs.getString(KEY_RECENT_APPS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val key = array.optString(i)
                    if (key.isNotEmpty()) add(key)
                }
            }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val PREFS_NAME = "widget_prefs_store"
        const val PHOTOS_DIR = "widget_photos"
        const val PHOTO_KEY_PREFIX = "photo_path:"
        const val KEY_RECENT_APPS = "recent_app_keys"
        const val MAX_RECENT_APPS = 20
    }
}
