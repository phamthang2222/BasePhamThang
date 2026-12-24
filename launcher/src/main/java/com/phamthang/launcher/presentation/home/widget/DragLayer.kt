package com.phamthang.launcher.presentation.home.widget

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout

/**
 * Lớp gốc của launcher: nhìn thấy mọi chạm trước các view con để nhận nhấn giữ, kéo icon và vuốt xuống,
 * đồng thời chứa icon "nổi" khi đang kéo.
 */
class DragLayer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    /** Nơi xử lý chạm; ý nghĩa các hàm giống hàm cùng tên của ViewGroup. */
    interface TouchHandler {
        fun onInterceptTouchEvent(event: MotionEvent): Boolean
        fun onTouchEvent(event: MotionEvent): Boolean
    }

    var touchHandler: TouchHandler? = null

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean =
        touchHandler?.onInterceptTouchEvent(ev) == true || super.onInterceptTouchEvent(ev)

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean =
        touchHandler?.onTouchEvent(event) == true || super.onTouchEvent(event)
}
