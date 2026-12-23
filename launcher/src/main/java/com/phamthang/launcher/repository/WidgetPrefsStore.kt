package com.phamthang.launcher.repository

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lưu trữ cục bộ cho widget: đường dẫn ảnh của widget Ảnh (copy vào bộ nhớ trong để không mất quyền URI)
 * và danh sách key các app mở gần đây cho widget Gợi ý ứng dụng.
 */
@Singleton
class WidgetPrefsStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /** Trả về map widgetKey -> đường dẫn file ảnh cục bộ còn tồn tại. */
    fun getPhotoUris(): Map<String, String> = buildMap {
        prefs.all.forEach { (prefKey, value) ->
            if (prefKey.startsWith(PHOTO_KEY_PREFIX)) {
                val path = value as? String ?: return@forEach
                if (File(path).exists()) {
                    put(prefKey.removePrefix(PHOTO_KEY_PREFIX), path)
                }
            }
        }
    }

    /**
     * Copy ảnh từ [sourceUri] vào `filesDir/widget_photos/<safeKey>.jpg` và lưu đường dẫn.
     * Trả về đường dẫn file nếu thành công, null nếu lỗi.
     */
    fun saveWidgetPhoto(widgetKey: String, sourceUri: Uri): String? = runCatching {
        val dir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
        val safeKey = widgetKey.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val prefKey = PHOTO_KEY_PREFIX + widgetKey
        val oldPath = prefs.getString(prefKey, null)
        val target = File(dir, "${safeKey}_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return@runCatching null
        val path = target.absolutePath
        prefs.edit().putString(prefKey, path).apply()
        if (oldPath != null && oldPath != path) {
            runCatching { File(oldPath).delete() }
        }
        path
    }.getOrNull()

    /** Xoá file ảnh và tuỳ chọn đã lưu của [widgetKey]. */
    fun removePhoto(widgetKey: String) {
        val prefKey = PHOTO_KEY_PREFIX + widgetKey
        val path = prefs.getString(prefKey, null)
        if (path != null) {
            runCatching { File(path).delete() }
        }
        prefs.edit().remove(prefKey).apply()
    }

    /** Ghi nhận [appKey] vừa được mở: đưa lên đầu danh sách, giữ tối đa [MAX_RECENT_APPS] mục. */
    @Synchronized
    fun recordAppLaunch(appKey: String) {
        val updated = buildList {
            add(appKey)
            getRecentAppKeys().forEach { key ->
                if (key != appKey && size < MAX_RECENT_APPS) add(key)
            }
        }
        val array = JSONArray()
        updated.forEach { array.put(it) }
        prefs.edit().putString(KEY_RECENT_APPS, array.toString()).apply()
    }

    /** Danh sách key các app mở gần đây nhất (tối đa [MAX_RECENT_APPS], mới nhất trước). */
    @Synchronized
    fun getRecentAppKeys(): List<String> {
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
