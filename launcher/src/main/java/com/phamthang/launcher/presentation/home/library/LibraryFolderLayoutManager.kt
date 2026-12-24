package com.phamthang.launcher.presentation.home.library

import android.content.Context
import android.graphics.Rect
import androidx.recyclerview.widget.GridLayoutManager

/**
 * Lưới app trong folder Thư viện, giữ khung kính ở cỡ cố định thay vì co theo số app:
 * rộng [LibraryFolderAdapter.COLUMNS] cột, cao từ [MIN_ROWS] đến [MAX_ROWS] hàng.
 * Nhiều app hơn thì khung giữ [MAX_ROWS] hàng và cuộn bên trong.
 */
internal class LibraryFolderLayoutManager(context: Context) : GridLayoutManager(context, LibraryFolderAdapter.COLUMNS) {

    /**
     * Đổi chiều cao lưới từ "vừa đủ số app" sang số hàng đã giới hạn. Chiều cao một hàng lấy từ ô đã đo thật
     * nên vẫn đúng khi người dùng đổi cỡ chữ. Màn hình quá thấp thì lưới tự thu lại theo [hSpec].
     */
    override fun setMeasuredDimension(childrenBounds: Rect, wSpec: Int, hSpec: Int) {
        val rowHeight = (0 until childCount).maxOfOrNull { index ->
            getChildAt(index)?.let(::getDecoratedMeasuredHeight) ?: 0
        } ?: 0
        val rows = ((itemCount + spanCount - 1) / spanCount).coerceIn(MIN_ROWS, MAX_ROWS)
        val bounds = Rect(childrenBounds)
        bounds.bottom = bounds.top + rowHeight * rows
        super.setMeasuredDimension(bounds, wSpec, hSpec)
    }

    private companion object {
        const val MIN_ROWS = 3
        const val MAX_ROWS = 4
    }
}
