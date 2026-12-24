package com.phamthang.launcher.platform.icon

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
import com.phamthang.launcher.coredata.R
import com.phamthang.launcher.common.ApplicationScope
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.domain.repository.AppLanguage
import com.phamthang.launcher.platform.locale.withLanguage
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.CustomAppIconRepository
import com.phamthang.launcher.domain.model.theme.AppliedThemeState
import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.domain.repository.ThemeAssetRepository
import com.phamthang.launcher.domain.model.theme.withFallback
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tải icon app và vẽ lại thành hình vuông bo góc kiểu iOS, có cache trong bộ nhớ.
 * Thứ tự ưu tiên: icon người dùng tự chọn cho app, rồi bộ icon của theme đang dùng, rồi icon gốc.
 * Icon app Lịch mặc định được vẽ động: thứ (màu đỏ) và ngày hôm nay, giống iOS.
 */
@Singleton
class IconProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val themeRepository: LauncherThemeRepository,
    private val iconPackAppMatcher: IconPackAppMatcher,
    private val themeAssets: ThemeAssetRepository,
    private val customIcons: CustomAppIconRepository,
    private val appLanguage: AppLanguage,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Vẽ icon đúng kích thước hiển thị (cộng chút dư cho lúc phóng to khi kéo) thay vì 192dp:
     * mỗi icon nhẹ hơn khoảng 9 lần nên cache giữ được toàn bộ app, vuốt trang không phải vẽ lại.
     */
    private val iconSizePx = context.resources.getDimensionPixelSize(R.dimen.launcher_icon_render_size)

    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    @Volatile
    private var calendarPackageLoaded = false

    /** Package của app Lịch mặc định (null nếu máy không có, chưa chọn mặc định, hoặc chưa nạp xong). */
    @Volatile
    private var calendarPackage: String? = null

    /** Ngày đang vẽ trên icon Lịch (yyyyDDD). */
    @Volatile
    private var calendarDayStamp: Int = todayStamp()

    /** Ngôn ngữ của tên thứ đang vẽ trên icon Lịch. */
    @Volatile
    private var calendarLanguage: String = appLanguage.code.value

    init {
        applicationScope.launch(ioDispatcher) { ensureCalendarPackageLoaded() }
    }

    /** Kiểu icon đang dùng: bộ icon của theme và các icon tự chọn. */
    val currentStyle: IconStyle
        get() = IconStyle(themeRepository.state.value.iconPackRef(), customIcons.customIcons.value)

    /** Phát lại mỗi khi [currentStyle] đổi; màn đang hiện icon cần gắn lại icon. */
    val styles: Flow<IconStyle> = combine(themeRepository.state, customIcons.customIcons) { theme, custom ->
        IconStyle(theme.iconPackRef(), custom)
    }.distinctUntilChanged()

    /** Icon đã có trong bộ nhớ theo kiểu đang dùng; null nếu chưa tải. */
    fun getCached(key: String): Bitmap? = cache.get(currentStyle.cacheKey(key))

    /**
     * Gọi khi đổi ngày/giờ/múi giờ hoặc quay lại màn Home. Trả về true nếu đã sang ngày mới
     * hoặc vừa đổi ngôn ngữ, và icon Lịch cần vẽ lại.
     */
    fun refreshDynamicIcons(): Boolean {
        val today = todayStamp()
        val language = appLanguage.code.value
        if (today == calendarDayStamp && language == calendarLanguage) return false
        calendarDayStamp = today
        calendarLanguage = language
        val pkg = calendarPackage ?: return false
        cache.snapshot().keys.filter { it.startsWith("$pkg/") }.forEach { cache.remove(it) }
        return true
    }

    /** Lấy icon của [app], chưa có trong bộ nhớ thì vẽ ở luồng nền. */
    suspend fun load(app: LauncherApp): Bitmap {
        awaitStyleSources()
        return load(app, currentStyle)
    }

    /** Icon của [app] nếu không có icon tự chọn: theo bộ icon đang dùng, không có thì là icon gốc. */
    suspend fun loadDefault(app: LauncherApp): Bitmap {
        awaitStyleSources()
        return load(app, IconStyle(currentStyle.pack))
    }

    private suspend fun awaitStyleSources() {
        themeRepository.awaitLoaded()
        customIcons.awaitLoaded()
    }

    private fun ensureCalendarPackageLoaded(): String? {
        if (!calendarPackageLoaded) {
            calendarPackage = resolveCalendarPackage()
            calendarPackageLoaded = true
        }
        return calendarPackage
    }

    private suspend fun load(app: LauncherApp, style: IconStyle): Bitmap {
        // Khoá cache chứa cả kiểu icon, nên đổi kiểu trong lúc đang vẽ không làm lẫn ảnh cũ.
        val cacheKey = style.cacheKey(app.key)
        cache.get(cacheKey)?.let { return it }
        return withContext(ioDispatcher) {
            val bitmap = style.customIcons[app.key]?.let(::loadCustomIcon)
                ?: style.pack?.let { loadThemedIcon(it, app) }
                ?: loadOriginalIcon(app, iconSizePx)
            cache.put(cacheKey, bitmap)
            bitmap
        }
    }

    /** Icon người dùng tự chọn; null nếu ảnh không còn trên máy. */
    private fun loadCustomIcon(iconId: String): Bitmap? = decode(customIcons.iconFile(iconId))?.let(::roundAndRecycle)

    /** Icon gốc của app; riêng app Lịch được vẽ thứ và ngày hôm nay. */
    private fun loadOriginalIcon(app: LauncherApp, size: Int): Bitmap {
        if (app.packageName == ensureCalendarPackageLoaded()) return renderCalendarIcon(size)
        val drawable = runCatching {
            context.packageManager.getActivityIcon(ComponentName(app.packageName, app.activityName))
        }.recoverCatching {
            // Mục Setting của launcher không ứng với activity nào: lấy icon của cả app.
            context.packageManager.getApplicationIcon(app.packageName)
        }.getOrNull() ?: context.packageManager.defaultActivityIcon
        return renderRoundedIcon(drawable.mutate(), size)
    }

    /**
     * Icon của [app] theo bộ [pack]: theme có sẵn đọc từ assets, theme server đọc từ ảnh đã tải.
     * App không có icon riêng thì đặt icon gốc lên ô nền của theme; theme không có ô nền thì trả về null.
     */
    private fun loadThemedIcon(pack: IconPackRef, app: LauncherApp): Bitmap? {
        val slot = iconPackAppMatcher.match(app)
        if (pack.id == BundledTheme.ICON_PACK_ID) {
            if (slot == null) return null
            val raw = runCatching {
                context.assets.open("theme/icons/${pack.id}/${slot.slotId}.png").use(BitmapFactory::decodeStream)
            }.getOrNull()
            return raw?.let(::roundAndRecycle)
        }
        slot?.withFallback().orEmpty()
            .firstNotNullOfOrNull { themeAssets.iconFile(pack.id, pack.version, it)?.let(::decode) }
            ?.let { return roundAndRecycle(it) }
        val base = themeAssets.iconBaseFile(pack.id, pack.version)?.let(::decode) ?: return null
        return drawOnBase(roundAndRecycle(base), app)
    }

    private fun decode(file: File): Bitmap? = BitmapFactory.decodeFile(file.path)

    /** Đặt icon gốc của [app], thu nhỏ, vào giữa ô nền [base]. */
    private fun drawOnBase(base: Bitmap, app: LauncherApp): Bitmap {
        val innerSize = (iconSizePx * BASE_ICON_RATIO).toInt().coerceAtLeast(1)
        val icon = loadOriginalIcon(app, innerSize)
        val offset = (iconSizePx - innerSize) / 2f
        Canvas(base).drawBitmap(icon, offset, offset, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        icon.recycle()
        return base
    }

    /** Bo góc ảnh [raw] ở cỡ hiển thị rồi giải phóng ảnh gốc. */
    private fun roundAndRecycle(raw: Bitmap): Bitmap =
        try {
            renderRoundedBitmap(raw, iconSizePx)
        } finally {
            if (!raw.isRecycled) raw.recycle()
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
    suspend fun preload(apps: List<LauncherApp>) = withContext(ioDispatcher) {
        apps.forEach { app -> load(app) }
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
        val weekdays = context.withLanguage(appLanguage.code.value).resources.getStringArray(R.array.launcher_weekdays_short)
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

    private fun AppliedThemeState.iconPackRef(): IconPackRef? =
        activeIconPackId?.let { IconPackRef(it, activeIconPackVersion) }

    /** Bộ icon và phiên bản của nó: server thay ảnh thì phiên bản tăng, phải vẽ lại icon. */
    data class IconPackRef(val id: String, val version: Int)

    /** Cách chọn icon cho mọi app: bộ [pack] của theme (null = icon gốc) và icon tự chọn theo từng app. */
    data class IconStyle(val pack: IconPackRef? = null, val customIcons: Map<String, String> = emptyMap()) {

        /** True nếu mọi app đều đang dùng icon gốc. */
        val isOriginal: Boolean get() = pack == null && customIcons.isEmpty()

        /** Khoá cache bắt đầu bằng [appKey] để xoá được theo package; đổi icon thì khoá đổi theo. */
        internal fun cacheKey(appKey: String): String =
            customIcons[appKey]?.let { "$appKey#$it" } ?: pack?.let { "$appKey@${it.id}:${it.version}" } ?: appKey
    }

    private companion object {
        /** Cỡ icon gốc so với ô nền của theme. */
        const val BASE_ICON_RATIO = 0.62f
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
