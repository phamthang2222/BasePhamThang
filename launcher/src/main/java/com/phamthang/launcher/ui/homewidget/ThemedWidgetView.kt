package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.model.WidgetSize
import com.phamthang.launcher.theme.server.WidgetColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Giao diện theo theme của một widget trên Home: màu và ảnh nền đã tải theo từng cỡ. */
data class HomeWidgetTheme(val colors: WidgetColors, val backgrounds: Map<WidgetSize, File>)

/**
 * Widget vẽ theo theme: ảnh nền của theme ở dưới, chữ và hình vẽ theo Figma ở trên.
 * Dùng cho các loại trong [SUPPORTED_KINDS]; các loại khác luôn giữ giao diện gốc.
 */
class ThemedWidgetView(context: Context, kind: WidgetKind) : FrameLayout(context), HomeWidgetContent {

    /** Lớp ảnh nền. Trên Home view tự đọc ảnh đã tải; màn xem trước tự đưa ảnh từ server vào đây. */
    val backgroundView = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }

    private val content: ThemedWidgetCanvas = when (kind) {
        WidgetKind.BATTERY -> ThemedBatteryCanvas(context)
        WidgetKind.CALENDAR -> ThemedCalendarCanvas(context)
        WidgetKind.ANALOG_CLOCK -> ThemedAnalogClockCanvas(context)
        WidgetKind.CLOCK -> ThemedDayCanvas(context)
        WidgetKind.APP_SUGGESTIONS -> ThemedAppsCanvas(context)
        else -> error("$kind has no themed look")
    }

    private var scope: CoroutineScope? = null
    private var loadJob: Job? = null
    private var wantedFile: File? = null

    init {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        addView(backgroundView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /** Vẽ widget đang nằm trên Home theo theme mà [snapshot] ghi cho [widgetKey]. */
    override fun render(snapshot: WidgetSnapshot, size: WidgetSize, widgetKey: String?) {
        val theme = snapshot.themeOf(widgetKey, size) ?: return
        renderContent(snapshot, size, theme.colors)
        theme.backgrounds[size]?.let(::showBackground)
    }

    /** Chỉ vẽ phần nội dung với màu [colors], không đụng tới ảnh nền. */
    fun renderContent(snapshot: WidgetSnapshot, size: WidgetSize, colors: WidgetColors) {
        content.render(snapshot, size, colors)
        contentDescription = content.contentDescription
    }

    private fun showBackground(file: File) {
        if (wantedFile == file) return
        wantedFile = file
        loadJob?.cancel()
        val cached = bitmapCache.get(file.path)
        if (cached != null) {
            backgroundView.setImageBitmap(cached)
            return
        }
        backgroundView.setImageDrawable(null)
        if (isAttachedToWindow) loadWantedFile()
    }

    /** Đọc ảnh ở luồng nền; chỉ chạy khi view đang trên màn hình, gắn lại thì đọc tiếp. */
    private fun loadWantedFile() {
        val file = wantedFile ?: return
        val activeScope = scope ?: CoroutineScope(Dispatchers.Main.immediate + SupervisorJob()).also { scope = it }
        loadJob = activeScope.launch {
            val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path) } ?: return@launch
            bitmapCache.put(file.path, bitmap)
            if (wantedFile == file) backgroundView.setImageBitmap(bitmap)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (backgroundView.drawable == null) loadWantedFile()
    }

    override fun onDetachedFromWindow() {
        scope?.cancel()
        scope = null
        super.onDetachedFromWindow()
    }

    companion object {
        /** Các loại widget mà theme có thể đổi giao diện. */
        val SUPPORTED_KINDS = setOf(
            WidgetKind.BATTERY,
            WidgetKind.CALENDAR,
            WidgetKind.ANALOG_CLOCK,
            WidgetKind.CLOCK,
            WidgetKind.APP_SUGGESTIONS,
        )

        private const val CACHE_SIZE_KB = 8 * 1024

        /** Ảnh nền đã đọc, để vuốt trang qua lại không phải đọc file lần nữa. */
        private val bitmapCache = object : LruCache<String, Bitmap>(CACHE_SIZE_KB) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
    }
}
