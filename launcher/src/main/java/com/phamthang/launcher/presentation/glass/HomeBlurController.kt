package com.phamthang.launcher.presentation.glass

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.widget.ImageView
import androidx.lifecycle.LifecycleCoroutineScope
import com.phamthang.launcher.R
import com.phamthang.launcher.presentation.motion.LauncherMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Làm mờ cả màn Home khi mở lớp phủ (tìm kiếm, bảng chọn, folder Thư viện).
 * Menu và hộp thoại không làm mờ, chỉ phủ lớp tối.
 *
 * Trước đây màn Home được làm mờ trực tiếp bằng RenderEffect (và blur cửa sổ của hệ thống), với bán kính
 * đổi ở từng khung hình: GPU phải blur toàn màn hình liên tục nên rất lag. Giờ làm như các launcher lớn:
 * 1. Chụp màn hình một lần ở cỡ 1/[DOWNSCALE] (PixelCopy, máy cũ thì tự vẽ view vào ảnh nhỏ).
 * 2. Ghép lên ảnh nền mờ của [GlassBackdrop] (cửa sổ trong suốt nên ảnh chụp không có hình nền) và
 *    làm mờ ảnh nhỏ đó ở luồng nền.
 * 3. Hiện ảnh mờ trong [layer] bằng hiệu ứng alpha: gần như không tốn gì.
 * Khi lớp mờ đã hiện hẳn, màn Home thật được ẩn để không phải vẽ lại phía dưới (icon lắc, đồng hồ...).
 * Không có ảnh nền mờ thì lớp mờ trong suốt ở chỗ hình nền: màn Home thật phải mờ dần đi cùng lúc,
 * nếu không icon nét sẽ lộ ra qua lớp mờ.
 *
 * Nhiều lớp phủ có thể cùng yêu cầu (ví dụ mở bảng chọn khi màn tìm kiếm chưa đóng hẳn): chỉ bỏ mờ khi
 * không còn lớp nào cần.
 */
internal class HomeBlurController(
    private val activity: Activity,
    private val scope: LifecycleCoroutineScope,
    /** Màn Home thật (lưới, Dock...). */
    private val content: View,
    /** Các view nằm dưới [content] cần có trong ảnh chụp ở máy cũ (nền Thư viện). */
    private val underlays: List<View>,
    /** ImageView toàn màn hình nằm ngay trên [content], dưới các lớp phủ. */
    private val layer: ImageView,
    private val backdrop: () -> BlurredWallpaper?,
) {
    private val owners = mutableSetOf<Any>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var captureJob: Job? = null

    /** Tăng mỗi lần đổi trạng thái để bỏ kết quả chụp cũ trả về muộn. */
    private var generation = 0

    /** true khi ảnh trong [layer] phủ kín (có hình nền mờ phía dưới), che được màn Home thật. */
    private var layerOpaque = false

    private val blurRadius: Int =
        (activity.resources.getDimension(R.dimen.launcher_overlay_blur_radius) / DOWNSCALE).toInt().coerceAtLeast(1)

    /**
     * true nếu lớp mờ có cả hình nền mờ phía sau, khi đó lớp phủ chỉ cần lớp màu tối.
     * false (không đọc được hình nền): lớp phủ dùng màu đậm hơn để vẫn dễ đọc.
     */
    val blursWallpaper: Boolean
        get() = backdrop() != null

    /** Lớp phủ [owner] báo cần làm mờ (khi mở) hoặc không cần nữa (khi đóng). */
    fun setBlurred(owner: Any, blurred: Boolean) {
        val wasBlurred = owners.isNotEmpty()
        if (blurred) owners.add(owner) else owners.remove(owner)
        val isBlurred = owners.isNotEmpty()
        if (wasBlurred != isBlurred) {
            if (isBlurred) blurIn() else blurOut()
        }
    }

    /** Chụp màn hình, làm mờ ở luồng nền rồi cho hiện dần. */
    private fun blurIn() {
        val token = ++generation
        layer.animate().cancel()
        // Lớp mờ cũ còn đang mờ dần đi: dùng lại luôn, không chụp lại (ảnh chụp sẽ dính chính lớp này).
        if (layer.visibility == View.VISIBLE && layer.drawable != null && layer.alpha > 0f) {
            fadeIn(token)
            return
        }
        val width = content.rootView.width
        val height = content.rootView.height
        if (width <= 0 || height <= 0) return
        capture(width / DOWNSCALE, height / DOWNSCALE) { shot ->
            if (token != generation) return@capture
            captureJob?.cancel()
            captureJob = scope.launch {
                val wallpaper = backdrop()
                val blurred = withContext(Dispatchers.Default) { compose(shot, wallpaper) }
                if (token != generation) return@launch
                layerOpaque = wallpaper != null
                layer.setImageBitmap(blurred)
                fadeIn(token)
            }
        }
    }

    /** Hiện dần lớp mờ thay cho màn Home thật; hiện hẳn rồi thì ẩn màn Home thật. */
    private fun fadeIn(token: Int) {
        content.animate().cancel()
        if (!layerOpaque) {
            content.animate()
                .alpha(0f)
                .setDuration(LauncherMotion.OVERLAY_IN_MS)
                .setInterpolator(LauncherMotion.EMPHASIZED)
                .start()
        }
        layer.visibility = View.VISIBLE
        layer.animate()
            .alpha(1f)
            .setDuration(LauncherMotion.OVERLAY_IN_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED)
            .withEndAction {
                if (token == generation) content.visibility = View.INVISIBLE
            }
            .start()
    }

    /** Hiện lại màn Home thật và cho lớp mờ tan dần. */
    private fun blurOut() {
        val token = ++generation
        captureJob?.cancel()
        content.visibility = View.VISIBLE
        content.animate().cancel()
        layer.animate().cancel()
        if (layer.visibility != View.VISIBLE || layer.alpha <= 0f) {
            content.alpha = 1f
            layer.visibility = View.GONE
            return
        }
        if (content.alpha < 1f) {
            content.animate()
                .alpha(1f)
                .setDuration(LauncherMotion.OVERLAY_OUT_MS)
                .setInterpolator(LauncherMotion.EXIT)
                .start()
        }
        layer.animate()
            .alpha(0f)
            .setDuration(LauncherMotion.OVERLAY_OUT_MS)
            .setInterpolator(LauncherMotion.EXIT)
            .withEndAction {
                if (token != generation) return@withEndAction
                layer.visibility = View.GONE
                layer.setImageDrawable(null)
            }
            .start()
    }

    /** Chụp khung hình gần nhất của cửa sổ vào ảnh [width]x[height]. */
    private fun capture(width: Int, height: Int, onResult: (Bitmap) -> Unit) {
        if (width <= 0 || height <= 0) return
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                PixelCopy.request(activity.window, bitmap, { result ->
                    if (result == PixelCopy.SUCCESS) onResult(bitmap) else onResult(drawViews(bitmap))
                }, mainHandler)
            }.onFailure { onResult(drawViews(bitmap)) }
        } else {
            onResult(drawViews(bitmap))
        }
    }

    /** Dự phòng: tự vẽ các view vào ảnh nhỏ (Android 7 không có PixelCopy cho cửa sổ). */
    private fun drawViews(bitmap: Bitmap): Bitmap {
        bitmap.eraseColor(0)
        val root = content.rootView
        val canvas = Canvas(bitmap)
        canvas.scale(bitmap.width.toFloat() / root.width, bitmap.height.toFloat() / root.height)
        val location = IntArray(2)
        (underlays + content).forEach { view ->
            if (view.visibility != View.VISIBLE || view.alpha <= 0f) return@forEach
            view.getLocationInWindow(location)
            val save = canvas.save()
            canvas.translate(location[0].toFloat(), location[1].toFloat())
            runCatching { view.draw(canvas) }
            canvas.restoreToCount(save)
        }
        return bitmap
    }

    /** Ghép ảnh chụp lên hình nền mờ rồi làm mờ (chạy ở luồng nền). */
    private fun compose(shot: Bitmap, wallpaper: BlurredWallpaper?): Bitmap {
        val width = shot.width
        val height = shot.height
        val merged = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(merged)
        if (wallpaper != null) {
            canvas.drawBitmap(wallpaper.bitmap, null, Rect(0, 0, width, height), null)
        }
        canvas.drawBitmap(shot, 0f, 0f, null)
        val pixels = IntArray(width * height)
        merged.getPixels(pixels, 0, width, 0, 0, width, height)
        val blurred = BoxBlur.blur(pixels, width, height, blurRadius)
        merged.setPixels(blurred, 0, width, 0, 0, width, height)
        return merged
    }

    private companion object {
        /** Chụp ở 1/4 kích thước màn hình: đủ cho ảnh sẽ bị làm mờ, nhẹ hơn 16 lần. */
        const val DOWNSCALE = 4
    }
}
