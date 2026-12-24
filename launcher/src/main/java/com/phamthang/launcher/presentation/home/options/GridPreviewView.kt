package com.phamthang.launcher.presentation.home.options

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.HomeLayout

/**
 * Hình thu nhỏ màn Home với lưới [grid]: khung máy bo góc, các ô icon tròn góc và Dock ở dưới.
 * Dùng trong bảng chọn Lưới và làm "trang" trong ô xem trước hiệu ứng chuyển trang.
 */
internal class GridPreviewView(
    context: Context,
    private val grid: GridSize,
    private val screenColor: Int = ContextCompat.getColor(context, R.color.launcher_preview_screen),
) : View(context) {

    private val density = resources.displayMetrics.density
    private val screenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = screenColor }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_preview_icon)
    }
    private val dockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.launcher_glass_fill)
    }
    private val rect = RectF()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val corner = w * SCREEN_CORNER_RATIO
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, corner, corner, screenPaint)

        val pad = w * PADDING_RATIO
        val dockHeight = h * DOCK_RATIO
        val gridTop = pad * 2f
        val gridBottom = h - dockHeight - pad * 2f
        val cellW = (w - pad * 2f) / grid.columns
        val cellH = (gridBottom - gridTop) / grid.rows
        val icon = minOf(cellW, cellH) * ICON_RATIO
        val iconCorner = icon * ICON_CORNER_RATIO
        for (row in 0 until grid.rows) {
            for (column in 0 until grid.columns) {
                val cx = pad + cellW * (column + 0.5f)
                val cy = gridTop + cellH * (row + 0.5f)
                rect.set(cx - icon / 2f, cy - icon / 2f, cx + icon / 2f, cy + icon / 2f)
                canvas.drawRoundRect(rect, iconCorner, iconCorner, iconPaint)
            }
        }

        rect.set(pad, h - dockHeight - pad, w - pad, h - pad)
        val dockCorner = dockHeight / 2.5f
        canvas.drawRoundRect(rect, dockCorner, dockCorner, dockPaint)
        // Giống màn Home thật: icon trên Dock không to hơn icon trên trang.
        val dockIcon = minOf(dockHeight * DOCK_ICON_RATIO, icon)
        val dockCell = (w - pad * 2f) / HomeLayout.DOCK_SIZE
        for (i in 0 until HomeLayout.DOCK_SIZE) {
            val cx = pad + dockCell * (i + 0.5f)
            val cy = h - pad - dockHeight / 2f
            rect.set(cx - dockIcon / 2f, cy - dockIcon / 2f, cx + dockIcon / 2f, cy + dockIcon / 2f)
            canvas.drawRoundRect(rect, dockIcon * ICON_CORNER_RATIO, dockIcon * ICON_CORNER_RATIO, iconPaint)
        }
    }

    private companion object {
        const val SCREEN_CORNER_RATIO = 0.16f
        const val PADDING_RATIO = 0.06f
        const val DOCK_RATIO = 0.13f
        const val ICON_RATIO = 0.68f
        const val ICON_CORNER_RATIO = 0.28f
        const val DOCK_ICON_RATIO = 0.62f
    }
}
