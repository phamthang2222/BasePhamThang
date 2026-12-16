package com.phamthang.launcher.utils

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import com.phamthang.launcher.R
import com.phamthang.launcher.model.LauncherApp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tải icon app và vẽ lại thành hình vuông bo góc kiểu iOS, có cache trong bộ nhớ.
 */
@Singleton
class IconProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val iconSizePx = context.resources.getDimensionPixelSize(R.dimen.launcher_icon_render_size)

    private val cache = object : LruCache<String, Bitmap>(CACHE_SIZE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun getCached(key: String): Bitmap? = cache.get(key)

    suspend fun load(app: LauncherApp): Bitmap {
        cache.get(app.key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val drawable = runCatching {
                context.packageManager.getActivityIcon(ComponentName(app.packageName, app.activityName))
            }.getOrNull() ?: context.packageManager.defaultActivityIcon
            val bitmap = renderRoundedIcon(drawable.mutate(), iconSizePx)
            cache.put(app.key, bitmap)
            bitmap
        }
    }

    fun clear() = cache.evictAll()

    private fun renderRoundedIcon(drawable: Drawable, size: Int): Bitmap {
        val content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val contentCanvas = Canvas(content)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            // Lớp adaptive rộng 108 đơn vị, phần nhìn thấy 72 đơn vị => tràn 1/4 mỗi cạnh.
            val overflow = size / 4
            drawable.background?.let {
                it.setBounds(-overflow, -overflow, size + overflow, size + overflow)
                it.draw(contentCanvas)
            }
            drawable.foreground?.let {
                it.setBounds(-overflow, -overflow, size + overflow, size + overflow)
                it.draw(contentCanvas)
            }
        } else {
            contentCanvas.drawColor(Color.WHITE)
            val padding = (size * LEGACY_PADDING_RATIO).toInt()
            drawable.setBounds(padding, padding, size - padding, size - padding)
            drawable.draw(contentCanvas)
        }

        val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val radius = size * CORNER_RATIO
        Canvas(result).drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)
        content.recycle()
        return result
    }

    private companion object {
        const val CACHE_SIZE_KB = 16 * 1024
        const val CORNER_RATIO = 0.225f
        const val LEGACY_PADDING_RATIO = 0.12f
    }
}
