package com.phamthang.launcher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import androidx.core.content.edit
import com.phamthang.launcher.glass.CropMath
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

/**
 * Lưu ảnh hình nền trong bộ nhớ riêng của app, kèm mã hình nền hệ thống lúc đặt
 * để biết sau đó người dùng có đổi hình nền ở nơi khác không.
 */
class LauncherWallpaperRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : LauncherWallpaperRepository {

    private val file: File get() = File(context.filesDir, FILE_NAME)
    private val prefs by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    override suspend fun applyPreset(
        preset: WallpaperPreset,
        screenWidth: Int,
        screenHeight: Int,
        alsoLockScreen: Boolean,
    ): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching { save(renderPreset(preset, screenWidth, screenHeight), alsoLockScreen) }
    }

    override suspend fun applyImage(
        uri: Uri,
        screenWidth: Int,
        screenHeight: Int,
        alsoLockScreen: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { save(decodeCropped(uri, screenWidth, screenHeight), alsoLockScreen) }
    }

    override suspend fun applyAsset(
        assetPath: String,
        screenWidth: Int,
        screenHeight: Int,
        alsoLockScreen: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { save(decodeAssetCropped(assetPath, screenWidth, screenHeight), alsoLockScreen) }
    }

    override suspend fun loadCurrent(maxSize: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists()) return@runCatching null
            val savedId = prefs.getInt(KEY_SYSTEM_ID, NO_ID)
            val currentId = WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
            // Người dùng đã đổi hình nền ngoài launcher: ảnh đã lưu không còn đúng.
            if (savedId == NO_ID || savedId != currentId) return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            val options = BitmapFactory.Options().apply {
                inSampleSize = CropMath.sampleSize(bounds.outWidth, bounds.outHeight, maxSize / 2, maxSize / 2)
            }
            BitmapFactory.decodeFile(file.path, options)
        }.getOrNull()
    }

    /** Ghi file rồi đặt làm hình nền hệ thống. Ghi ra file tạm trước để không bao giờ có ảnh dở dang. */
    private suspend fun save(bitmap: Bitmap, alsoLockScreen: Boolean) = withContext(Dispatchers.IO) {
        val temp = File(context.filesDir, "$FILE_NAME.tmp")
        FileOutputStream(temp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
        val manager = WallpaperManager.getInstance(context)
        val flags = if (alsoLockScreen) {
            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        } else {
            WallpaperManager.FLAG_SYSTEM
        }
        val id = manager.setBitmap(bitmap, null, true, flags)
        val savedId = if (id > 0) id else manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        prefs.edit(commit = true) { putInt(KEY_SYSTEM_ID, savedId) }
    }

    /** Vẽ dải màu chéo và quầng sáng ở góc trên trái. */
    private fun renderPreset(preset: WallpaperPreset, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val gradient = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                preset.colors.toIntArray(), null, Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), gradient)
        val glowRadius = width * GLOW_RADIUS_RATIO
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * GLOW_X_RATIO, height * GLOW_Y_RATIO, glowRadius,
                preset.glowColor, 0, Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glow)
        return bitmap
    }

    /** Đọc ảnh người dùng chọn ở cỡ vừa đủ (đỡ tốn bộ nhớ) rồi cắt giữa cho khớp màn hình. */
    private fun decodeCropped(uri: Uri, width: Int, height: Int): Bitmap {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = CropMath.sampleSize(bounds.outWidth, bounds.outHeight, width, height)
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Không đọc được ảnh")
        return cropAndScale(decoded, width, height)
    }

    /** Đọc ảnh hình nền từ assets với giảm mẫu và cắt giữa cho khớp màn hình. */
    private fun decodeAssetCropped(assetPath: String, width: Int, height: Int): Bitmap {
        val targetWidth = width.coerceAtLeast(1)
        val targetHeight = height.coerceAtLeast(1)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = CropMath.sampleSize(bounds.outWidth, bounds.outHeight, targetWidth, targetHeight)
        }
        val decoded = context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Could not decode wallpaper asset: $assetPath")
        return cropAndScale(decoded, targetWidth, targetHeight)
    }

    /** Cắt giữa và co giãn bitmap về đúng kích thước màn hình, giải phóng bitmap trung gian nếu có. */
    private fun cropAndScale(decoded: Bitmap, width: Int, height: Int): Bitmap {
        val crop = CropMath.centerCrop(decoded.width, decoded.height, width, height)
        val cropped = Bitmap.createBitmap(decoded, crop.left, crop.top, crop.width, crop.height)
        if (cropped !== decoded && !decoded.isRecycled) decoded.recycle()
        val scaled = Bitmap.createScaledBitmap(cropped, width, height, true)
        if (scaled !== cropped && !cropped.isRecycled) cropped.recycle()
        return scaled
    }

    private companion object {
        const val FILE_NAME = "launcher_wallpaper.jpg"
        const val PREFS_NAME = "launcher_wallpaper"
        const val KEY_SYSTEM_ID = "system_wallpaper_id"
        const val NO_ID = -1
        const val JPEG_QUALITY = 92
        const val GLOW_RADIUS_RATIO = 0.9f
        const val GLOW_X_RATIO = 0.2f
        const val GLOW_Y_RATIO = 0.15f
    }
}
