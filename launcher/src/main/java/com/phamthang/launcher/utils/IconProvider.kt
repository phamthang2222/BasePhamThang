package com.phamthang.launcher.utils

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.theme.IconPackAppMatcher
import com.phamthang.launcher.theme.LauncherThemeRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tải icon app và vẽ lại thành hình vuông bo góc kiểu iOS, có cache trong bộ nhớ.
 * Icon app Lịch mặc định được vẽ động: thứ (màu đỏ) và ngày hôm nay, giống iOS.
 */
@Singleton
class IconProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val themeRepository: LauncherThemeRepository,
    private val iconPackAppMatcher: IconPackAppMatcher,
) {
    /**
     * Vẽ icon đúng kích thước hiển thị (cộng chút dư cho lúc phóng to khi kéo) thay vì 192dp:
     * mỗi icon nhẹ hơn khoảng 9 lần nên cache giữ được toàn bộ app, vuốt trang không phải vẽ lại.
     */
    private val iconSizePx = context.resources.getDimensionPixelSize(R.dimen.launcher_icon_render_size)

    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    /** Package của app Lịch mặc định (null nếu máy không có hoặc chưa chọn mặc định). */
    private val calendarPackage: String? by lazy { resolveCalendarPackage() }

    /** Ngày đang vẽ trên icon Lịch (yyyyDDD). */
    @Volatile
    private var calendarDayStamp: Int = todayStamp()

    /** ID của icon pack đang áp dụng (null = icon mặc định của hệ thống). */
    @Volatile
    private var currentPackId: String? = themeRepository.state.value.activeIconPackId

    /** Icon đã có trong bộ nhớ; null nếu chưa tải. */
    fun getCached(key: String): Bitmap? = cache.get(key)

    /** Xoá toàn bộ cache icon trong bộ nhớ. */
    fun clearCache() {
        cache.evictAll()
    }

    /**
     * Áp dụng icon pack [packId] (null = về icon mặc định).
     * Trả về `true` nếu pack thay đổi và cache đã được xoá.
     */
    fun applyActiveIconPack(packId: String?): Boolean = synchronized(this) {
        if (packId == currentPackId) return false
        currentPackId = packId
        clearCache()
        true
    }

    /**
     * Gọi khi đổi ngày/giờ/múi giờ hoặc quay lại màn Home. Trả về true nếu đã sang ngày mới
     * và icon Lịch cần vẽ lại.
     */
    fun refreshDynamicIcons(): Boolean {
        val today = todayStamp()
        if (today == calendarDayStamp) return false
        calendarDayStamp = today
        if (currentPackId != null) return false
        val pkg = calendarPackage ?: return false
        cache.snapshot().keys.filter { it.startsWith("$pkg/") }.forEach { cache.remove(it) }
        return true
    }

    /** Lấy icon của [app], chưa có trong bộ nhớ thì vẽ ở luồng nền. */
    suspend fun load(app: LauncherApp): Bitmap {
        cache.get(app.key)?.let { return it }
        val packId = currentPackId
        return withContext(Dispatchers.IO) {
            if (packId != null) {
                loadThemedIcon(packId, app)?.let { themed ->
                    if (currentPackId == packId) cache.put(app.key, themed)
                    return@withContext themed
                }
            }
            val bitmap = if (app.packageName == calendarPackage) {
                renderCalendarIcon(iconSizePx)
            } else {
                val drawable = runCatching {
                    context.packageManager.getActivityIcon(ComponentName(app.packageName, app.activityName))
                }.getOrNull() ?: context.packageManager.defaultActivityIcon
                renderRoundedIcon(drawable.mutate(), iconSizePx)
            }
            if (currentPackId == packId) cache.put(app.key, bitmap)
            bitmap
        }
    }

    /** Tải icon từ asset của pack; null nếu app không khớp slot hoặc asset thiếu/lỗi. */
    private fun loadThemedIcon(packId: String, app: LauncherApp): Bitmap? {
        val slot = iconPackAppMatcher.match(app) ?: return null
        val assetPath = "theme/icons/$packId/${slot.slotId}.png"
        val raw = runCatching {
            context.assets.open(assetPath).use { stream -> BitmapFactory.decodeStream(stream) }
        }.getOrNull() ?: return null
        return try {
            renderRoundedBitmap(raw, iconSizePx)
        } finally {
            if (!raw.isRecycled) raw.recycle()
        }
    }

    /** Vẽ bitmap có sẵn vào hình vuông bo góc với cùng tỉ lệ squircle [CORNER_RATIO]. */
    private fun renderRoundedBitmap(source: Bitmap, size: Int): Bitmap {
        val scaled = if (source.width == size && source.height == size) {
            source
        } else {
            val canvasBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(canvasBitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(source, null, Rect(0, 0, size, size), paint)
            canvasBitmap
        }
        val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val radius = size * CORNER_RATIO
        Canvas(result).drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)
        if (scaled !== source && !scaled.isRecycled) scaled.recycle()
        return result
    }

    /**
     * Tải trước icon vào cache (theo thứ tự truyền vào, nên đưa Dock và trang đầu lên trước)
     * để lần đầu vuốt sang trang mới không thấy icon trống rồi mới hiện.
     */
    suspend fun preload(apps: List<LauncherApp>) = withContext(Dispatchers.IO) {
        apps.forEach { app -> if (cache.get(app.key) == null) load(app) }
    }

    /** Bộ nhớ dành cho icon: một phần bộ nhớ của app, trong khoảng cho phép. */
    private fun cacheSizeKb(): Int {
        val maxKb = (Runtime.getRuntime().maxMemory() / BYTES_PER_KB).toInt()
        return (maxKb / CACHE_MEMORY_FRACTION).coerceIn(MIN_CACHE_SIZE_KB, MAX_CACHE_SIZE_KB)
    }

    /** Vẽ icon thành hình vuông bo góc; icon kiểu cũ được đặt trên nền trắng. */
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

    /** Vẽ icon Lịch với thứ và ngày hôm nay. */
    private fun renderCalendarIcon(size: Int): Bitmap {
        val calendar = Calendar.getInstance()
        val weekdays = context.resources.getStringArray(R.array.launcher_weekdays_short)
        val weekday = weekdays.getOrElse(calendar.get(Calendar.DAY_OF_WEEK) - 1) { "" }
        val day = calendar.get(Calendar.DAY_OF_MONTH).toString()

        val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val radius = size * CORNER_RATIO
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.launcher_calendar_bg)
        }
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, background)

        val weekdayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.launcher_calendar_weekday)
            textSize = size * CALENDAR_WEEKDAY_RATIO
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        canvas.drawText(weekday, size / 2f, size * CALENDAR_WEEKDAY_BASELINE, weekdayPaint)

        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.launcher_calendar_day)
            textSize = size * CALENDAR_DAY_RATIO
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        canvas.drawText(day, size / 2f, size * CALENDAR_DAY_BASELINE, dayPaint)
        return result
    }

    /** App Lịch mặc định của máy; bỏ qua nếu hệ thống trả về hộp thoại chọn app. */
    private fun resolveCalendarPackage(): String? = runCatching {
        val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
        context.packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName
    }.getOrNull()?.takeIf { it != SYSTEM_RESOLVER_PACKAGE }

    /** Mã của ngày hôm nay, để biết đã sang ngày mới chưa. */
    private fun todayStamp(): Int {
        val calendar = Calendar.getInstance()
        return calendar.get(Calendar.YEAR) * DAYS_PER_YEAR_STAMP + calendar.get(Calendar.DAY_OF_YEAR)
    }

    private companion object {
        const val SYSTEM_RESOLVER_PACKAGE = "android"
        const val DAYS_PER_YEAR_STAMP = 1000
        const val CALENDAR_WEEKDAY_RATIO = 0.17f
        const val CALENDAR_WEEKDAY_BASELINE = 0.3f
        const val CALENDAR_DAY_RATIO = 0.52f
        const val CALENDAR_DAY_BASELINE = 0.8f
        const val BYTES_PER_KB = 1024L
        const val CACHE_MEMORY_FRACTION = 8
        const val MIN_CACHE_SIZE_KB = 16 * 1024
        const val MAX_CACHE_SIZE_KB = 64 * 1024
        const val CORNER_RATIO = 0.225f
        const val LEGACY_PADDING_RATIO = 0.12f
    }
}
