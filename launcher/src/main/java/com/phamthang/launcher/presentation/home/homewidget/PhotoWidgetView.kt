package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.LayoutInflater
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.WidgetLauncherPhotoBinding
import com.phamthang.launcher.domain.model.home.WidgetSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Widget Ảnh: hiển thị toàn khung bo góc 24dp với viền kính mảnh.
 * Tải ảnh từ [WidgetSnapshot.photoUris] theo widgetKey nếu có, mặc định dùng ảnh mẫu.
 */
internal class PhotoWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherPhotoBinding.inflate(LayoutInflater.from(context), this, true)
    private var scope: CoroutineScope? = null
    private var loadJob: Job? = null
    private var loadedPath: String? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (scope == null) {
            scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        }
    }

    override fun onDetachedFromWindow() {
        loadJob?.cancel()
        scope?.cancel()
        scope = null
        super.onDetachedFromWindow()
    }

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        contentDescription = context.getString(R.string.launcher_widget_photo)
        val path = currentWidgetKey?.let { snapshot.photoUris[it] }?.takeIf { it.isNotBlank() }
        if (path == null) {
            loadJob?.cancel()
            loadedPath = null
            binding.ivWidgetPhoto.setImageResource(R.drawable.img_widget_photo_default)
            return
        }
        if (path == loadedPath) return
        loadedPath = path
        loadJob?.cancel()
        val activeScope = scope ?: CoroutineScope(Dispatchers.Main + SupervisorJob()).also { scope = it }
        loadJob = activeScope.launch {
            val bitmap = withContext(Dispatchers.IO) { decodeSampledBitmap(path) }
            if (loadedPath != path) return@launch
            if (bitmap != null) {
                binding.ivWidgetPhoto.setImageBitmap(bitmap)
            } else {
                binding.ivWidgetPhoto.setImageResource(R.drawable.img_widget_photo_default)
            }
        }
    }

    private fun decodeSampledBitmap(path: String): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        val maxDim = MAX_DECODE_DIM
        var sample = 1
        while (options.outWidth / sample > maxDim || options.outHeight / sample > maxDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeFile(path, decodeOpts) }.getOrNull()
    }

    private companion object {
        const val MAX_DECODE_DIM = 800
    }
}
