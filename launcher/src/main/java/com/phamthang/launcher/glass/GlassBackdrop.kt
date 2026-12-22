package com.phamthang.launcher.glass

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ảnh hình nền đã cắt đúng tỉ lệ màn hình, thu nhỏ và làm mờ.
 * [bitmap] phủ đúng toàn màn hình [screenWidth]x[screenHeight] (pixel).
 * [strongBitmap]: cùng ảnh nhưng mờ đậm hơn (nền Thư viện ứng dụng), làm sẵn một lần
 * để không phải blur toàn màn hình ở mỗi khung hình khi vuốt sang Thư viện.
 */
class BlurredWallpaper(
    val bitmap: Bitmap,
    val strongBitmap: Bitmap,
    val screenWidth: Int,
    val screenHeight: Int,
)

/** Màn hình nào chứa [GlassView] thì cung cấp ảnh nền mờ qua interface này. */
interface GlassBackdropHost {
    val glassBackdrop: BlurredWallpaper?
}

/**
 * Chuẩn bị ảnh nền mờ dùng chung cho mọi [GlassView] (Dock, menu, tìm kiếm...).
 * Làm mờ một lần trên ảnh nhỏ nên rất nhẹ, các view chỉ việc vẽ lại vùng nằm sau chúng.
 */
@Singleton
class GlassBackdrop @Inject constructor(
    @ApplicationContext private val context: Context,
    private val source: WallpaperSource,
) {
    private val _wallpaper = MutableStateFlow<BlurredWallpaper?>(null)
    val wallpaper: StateFlow<BlurredWallpaper?> = _wallpaper.asStateFlow()

    private val mutex = Mutex()
    private var loadedKey: String? = null

    /** Đọc lại hình nền nếu đã đổi (gọi ở onResume). Không làm gì nếu hình nền và màn hình như cũ. */
    suspend fun refresh(screenWidth: Int, screenHeight: Int) = mutex.withLock {
        if (screenWidth <= 0 || screenHeight <= 0) return@withLock
        // Hỏi mã hình nền là gọi sang tiến trình hệ thống: không làm ở luồng chính.
        val id = withContext(Dispatchers.IO) { wallpaperId() }
        val key = "$id:$screenWidth:$screenHeight"
        if (key == loadedKey) return@withLock
        val result = withContext(Dispatchers.Default) { build(screenWidth, screenHeight) }
        loadedKey = key
        _wallpaper.value = result
    }

    /** Cắt hình nền theo màn hình, thu nhỏ rồi làm mờ hai mức; null nếu không đọc được hình nền. */
    private suspend fun build(screenWidth: Int, screenHeight: Int): BlurredWallpaper? {
        val raw = source.load(LOAD_MAX_SIZE) ?: return null
        return runCatching {
            val crop = CropMath.centerCrop(raw.width, raw.height, screenWidth, screenHeight)
            if (crop.width <= 0 || crop.height <= 0) return null
            val width = (screenWidth / DOWNSCALE).coerceAtLeast(1)
            val height = (screenHeight / DOWNSCALE).coerceAtLeast(1)
            val cropped = Bitmap.createBitmap(raw, crop.left, crop.top, crop.width, crop.height)
            val small = Bitmap.createScaledBitmap(cropped, width, height, true)
            val pixels = IntArray(width * height)
            small.getPixels(pixels, 0, width, 0, 0, width, height)
            val blurred = BoxBlur.blur(pixels, width, height, BLUR_RADIUS)
            val bitmap = Bitmap.createBitmap(blurred, width, height, Bitmap.Config.ARGB_8888)
            val strong = BoxBlur.blur(blurred, width, height, STRONG_EXTRA_RADIUS)
            val strongBitmap = Bitmap.createBitmap(strong, width, height, Bitmap.Config.ARGB_8888)
            BlurredWallpaper(bitmap, strongBitmap, screenWidth, screenHeight)
        }.getOrNull()
    }

    /** Mã của hình nền hệ thống, đổi mỗi khi người dùng đổi hình nền; -1 nếu không đọc được. */
    private fun wallpaperId(): Int =
        runCatching { WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM) }
            .getOrDefault(-1)

    private companion object {
        /** Cạnh dài tối đa (px) của ảnh đọc vào. */
        const val LOAD_MAX_SIZE = 720
        const val DOWNSCALE = 8

        /** Bán kính tính trên ảnh đã thu nhỏ 1/8, tương đương khoảng 40px trên màn hình. */
        const val BLUR_RADIUS = 5

        /** Làm mờ thêm cho nền Thư viện (tương đương RenderEffect 28dp trước đây). */
        const val STRONG_EXTRA_RADIUS = 9
    }
}
