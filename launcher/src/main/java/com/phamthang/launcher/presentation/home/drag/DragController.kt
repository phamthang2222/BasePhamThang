package com.phamthang.launcher.presentation.home.drag

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.view.doOnPreDraw
import com.phamthang.launcher.R
import com.phamthang.launcher.presentation.motion.LauncherMotion
import com.phamthang.launcher.presentation.home.widget.DragLayer
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Icon hoặc widget được nhấn trúng: key, view ô trên lưới, view hiển thị (ảnh icon hoặc thẻ widget)
 * và ảnh để vẽ bản "nổi" khi kéo.
 */
internal data class DragSource(
    val key: String,
    val cellView: View,
    val iconView: View,
    /** Ảnh để vẽ bản nổi; chỉ tạo khi thật sự bắt đầu kéo (chụp widget khá tốn). */
    val loadBitmap: () -> Bitmap?,
)

/** Màn hình chứa lưới cung cấp các thao tác này cho [DragController]. */
internal interface DragHost {
    val isEditMode: Boolean

    /** Có nhận cử chỉ bắt đầu tại điểm này không (ví dụ: không khi đang ở Thư viện hay tìm kiếm). */
    fun canHandleGestureAt(rawX: Float, rawY: Float): Boolean

    /** App hoặc widget dưới ngón tay; null nếu là chỗ trống. */
    fun hitTestIcon(rawX: Float, rawY: Float): DragSource?

    /** Nhấn giữ app hoặc widget ngoài chế độ sửa. */
    fun onIconLongPress(source: DragSource)

    /** Nhấn giữ chỗ trống ngoài chế độ sửa. */
    fun onEmptyLongPress()

    /** Chạm chỗ trống trong chế độ sửa. */
    fun onEmptyTap()

    /** Vuốt xuống trên màn Home. */
    fun onSwipeDown()

    /** Bắt đầu nhấc icon lên: ẩn ô thật, chuẩn bị xem trước. */
    fun onDragStarted(source: DragSource)

    /** Ngón tay di chuyển khi đang kéo: cập nhật vị trí xem trước. */
    fun onDragMoved(rawX: Float, rawY: Float)

    /** Đổi trang khi giữ icon ở mép; direction -1 = trang trước, 1 = trang sau. Trả về true nếu đã đổi. */
    fun onEdgeHover(direction: Int): Boolean

    /** Thả icon: lưu bố cục mới (hoặc huỷ nếu không thả được) và vẽ lại lưới. */
    fun onDrop(rawX: Float, rawY: Float)

    /** Khung icon thật sau khi thả (toạ độ screen) để icon nổi bay về; null nếu không thấy. */
    fun findIconRectOnScreen(key: String): Rect?

    /** Icon nổi đã bay về chỗ xong: hiện lại ô thật. */
    fun onDragFinished(key: String)
}

/**
 * Bộ xử lý cử chỉ cho màn Home kiểu iOS:
 * - Nhấn giữ icon: ngoài chế độ sửa thì hiện menu, kéo tiếp thì vào chế độ sửa và nhấc icon lên.
 * - Trong chế độ sửa: chạm giữ ngắn rồi kéo để di chuyển icon; chạm chỗ trống để thoát.
 * - Nhấn giữ chỗ trống: vào chế độ sửa. Vuốt xuống: mở tìm kiếm.
 * - Khi đang kéo: giữ ở mép trái/phải để sang trang, thả để đặt icon.
 */
internal class DragController(
    private val dragLayer: DragLayer,
    private val host: DragHost,
) : DragLayer.TouchHandler {

    /** Các bước của một cử chỉ. */
    private enum class State {
        /** Chưa có ngón tay nào chạm. */
        IDLE,

        /** Cử chỉ này để view khác xử lý. */
        IGNORED,

        /** Đang chạm, chưa biết là bấm, nhấn giữ hay vuốt. */
        PRESSING,

        /** Menu nhấn giữ đang mở mà ngón tay chưa nhấc: kéo tiếp là di chuyển icon. */
        MENU_SHOWN,

        /** Đang vuốt xuống để mở tìm kiếm. */
        SWIPING,

        /** Đang kéo icon. */
        DRAGGING,

        /** Đã thả, icon đang bay về chỗ. */
        SETTLING,
    }

    private val handler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(dragLayer.context).scaledTouchSlop
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private val resources = dragLayer.resources
    private val swipeThreshold = resources.getDimensionPixelSize(R.dimen.launcher_swipe_down_threshold)
    private val edgeWidth = resources.getDimensionPixelSize(R.dimen.launcher_drag_edge_width)

    private var state = State.IDLE
    private var downX = 0f
    private var downY = 0f
    private var pressSource: DragSource? = null
    private var longPressFired = false

    private var dragSource: DragSource? = null
    private var dragView: ImageView? = null
    private var touchOffsetX = 0f
    private var touchOffsetY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var edgeDirection = 0

    /** Chạm mới khi icon còn đang bay về chỗ: nuốt cả cử chỉ để không lọt xuống lưới phía dưới. */
    private var swallowGesture = false

    private val longPressRunnable = Runnable { onLongPress() }
    private val edgeRunnable = Runnable { onEdgeTimeout() }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                onDown(event)
                return swallowGesture
            }
            MotionEvent.ACTION_POINTER_DOWN -> onSecondPointer()
            MotionEvent.ACTION_MOVE -> return onMoveBeforeDrag(event)
            MotionEvent.ACTION_UP -> return onUpBeforeDrag(event)
            MotionEvent.ACTION_CANCEL -> reset()
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (swallowGesture) {
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                swallowGesture = false
            }
            return true
        }
        when (state) {
            State.DRAGGING -> when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> moveDrag(event.rawX, event.rawY)
                MotionEvent.ACTION_UP -> drop(event.rawX, event.rawY)
                MotionEvent.ACTION_CANCEL -> drop(Float.NaN, Float.NaN)
            }

            State.MENU_SHOWN -> when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> if (distanceFromDown(event) > touchSlop) startDragFromPress(event)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> reset()
            }

            State.SWIPING -> when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> if (event.rawY - downY > swipeThreshold) {
                    host.onSwipeDown()
                    state = State.IGNORED
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> reset()
            }

            // Không view con nào nhận chạm (ví dụ chỗ trống trên Dock) nên sự kiện tới thẳng đây.
            State.PRESSING -> when (event.actionMasked) {
                MotionEvent.ACTION_POINTER_DOWN -> onSecondPointer()
                MotionEvent.ACTION_MOVE -> onMoveBeforeDrag(event)
                MotionEvent.ACTION_UP -> onUpBeforeDrag(event)
                MotionEvent.ACTION_CANCEL -> reset()
            }

            State.IGNORED -> if (event.actionMasked == MotionEvent.ACTION_UP ||
                event.actionMasked == MotionEvent.ACTION_CANCEL
            ) {
                reset()
            }

            else -> Unit
        }
        return state != State.IDLE
    }

    /** Huỷ mọi cử chỉ đang dở (ví dụ khi rời launcher): icon đang kéo được trả về chỗ cũ. */
    fun cancel() {
        swallowGesture = false
        if (state == State.DRAGGING) {
            drop(Float.NaN, Float.NaN)
        } else {
            reset()
        }
    }

    /** Ngón tay vừa chạm: xác định chạm vào gì và bắt đầu đếm giờ nhấn giữ. */
    private fun onDown(event: MotionEvent) {
        swallowGesture = false
        when (state) {
            State.SETTLING -> {
                swallowGesture = true
                return
            }
            // Lần kéo trước không nhận được UP/CANCEL: thả icon về chỗ cũ trước khi bắt đầu cử chỉ mới.
            State.DRAGGING -> {
                drop(Float.NaN, Float.NaN)
                swallowGesture = true
                return
            }
            else -> Unit
        }
        handler.removeCallbacks(longPressRunnable)
        downX = event.rawX
        downY = event.rawY
        longPressFired = false
        if (!host.canHandleGestureAt(downX, downY)) {
            state = State.IGNORED
            return
        }
        state = State.PRESSING
        pressSource = host.hitTestIcon(downX, downY)
        val timeout = if (host.isEditMode && pressSource != null) EDIT_MODE_PRESS_MS else longPressTimeout
        handler.postDelayed(longPressRunnable, timeout)
    }

    /**
     * Di chuyển khi chưa kéo: quyết định đây là kéo icon, vuốt xuống, hay vuốt trang (để ViewPager2 xử lý).
     * Trả về true nếu giành lấy cử chỉ từ các view con.
     */
    private fun onMoveBeforeDrag(event: MotionEvent): Boolean {
        when (state) {
            State.PRESSING -> {
                if (distanceFromDown(event) <= touchSlop) return false
                handler.removeCallbacks(longPressRunnable)
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                val source = pressSource
                return when {
                    // Trong chế độ sửa, chạm vào icon rồi kéo luôn là di chuyển icon.
                    host.isEditMode && source != null && longPressFired -> {
                        startDragFromPress(event)
                        true
                    }

                    !host.isEditMode && dy > 0 && abs(dy) > abs(dx) * SWIPE_RATIO -> {
                        state = State.SWIPING
                        true
                    }

                    else -> {
                        state = State.IGNORED
                        false
                    }
                }
            }

            State.MENU_SHOWN -> {
                if (distanceFromDown(event) > touchSlop) {
                    startDragFromPress(event)
                }
                return true
            }

            State.DRAGGING, State.SWIPING -> return true
            else -> return false
        }
    }

    /** Nhấc ngón tay khi chưa kéo. Trả về true để view con không coi đây là một lần bấm. */
    private fun onUpBeforeDrag(event: MotionEvent): Boolean {
        val intercept = when (state) {
            State.PRESSING -> {
                handler.removeCallbacks(longPressRunnable)
                if (pressSource == null && host.isEditMode && distanceFromDown(event) <= touchSlop) {
                    host.onEmptyTap()
                }
                // Đã nhấn giữ icon trong chế độ sửa mà không kéo: không coi là bấm.
                longPressFired
            }

            State.MENU_SHOWN, State.DRAGGING, State.SWIPING -> true
            else -> false
        }
        if (state == State.DRAGGING) {
            drop(event.rawX, event.rawY)
        } else if (state != State.SETTLING) {
            reset()
        }
        return intercept
    }

    /** Ngón thứ hai chạm xuống: không phải nhấn giữ hay vuốt xuống nữa. */
    private fun onSecondPointer() {
        if (state != State.PRESSING && state != State.SWIPING) return
        handler.removeCallbacks(longPressRunnable)
        pressSource?.cellView?.animate()?.scaleX(1f)?.scaleY(1f)?.setDuration(PRESS_ANIM_MS)?.start()
        state = State.IGNORED
    }

    /** Hết giờ nhấn giữ: chỗ trống thì vào chế độ sửa, icon thì mở menu, còn đang sửa thì chờ kéo. */
    private fun onLongPress() {
        if (state != State.PRESSING) return
        // Trong lúc chờ, trang có thể đã bắt đầu trượt hoặc một lớp phủ vừa mở: bỏ qua nhấn giữ.
        if (!host.canHandleGestureAt(downX, downY)) {
            reset()
            state = State.IGNORED
            return
        }
        longPressFired = true
        val source = pressSource
        when {
            source == null -> {
                state = State.IGNORED
                if (!host.isEditMode) host.onEmptyLongPress()
            }

            host.isEditMode -> {
                // Chờ ngón tay di chuyển để bắt đầu kéo (xử lý trong onMoveBeforeDrag).
                source.cellView.animate().scaleX(PRESS_SCALE).scaleY(PRESS_SCALE).setDuration(PRESS_ANIM_MS).start()
            }

            else -> {
                state = State.MENU_SHOWN
                host.onIconLongPress(source)
            }
        }
    }

    /** Chuyển từ nhấn giữ sang kéo. */
    private fun startDragFromPress(event: MotionEvent) {
        val source = pressSource ?: run {
            state = State.IGNORED
            return
        }
        source.cellView.animate().cancel()
        source.cellView.scaleX = 1f
        source.cellView.scaleY = 1f

        // Snapshot trước khi gọi host.onDragStarted(source) vì enterEditMode/renderLatest có thể rebind view.
        val iconLocation = IntArray(2).also { source.iconView.getLocationOnScreen(it) }
        val fallbackSize = resources.getDimensionPixelSize(R.dimen.launcher_icon_size)
        val width = source.iconView.width.takeIf { it > 0 } ?: fallbackSize
        val height = source.iconView.height.takeIf { it > 0 } ?: fallbackSize
        val bitmap = source.loadBitmap()
        val fallbackDrawable = if (bitmap == null) (source.iconView as? ImageView)?.drawable else null

        host.onDragStarted(source)
        dragSource = source
        createDragView(iconLocation, width, height, bitmap, fallbackDrawable)
        state = State.DRAGGING
        moveDrag(event.rawX, event.rawY)
    }

    /** Tạo bản icon nổi đúng chỗ icon thật rồi phóng to nhẹ. */
    private fun createDragView(
        iconLocation: IntArray,
        width: Int,
        height: Int,
        bitmap: Bitmap?,
        fallbackDrawable: Drawable?,
    ) {
        dragView?.let { (it.parent as? ViewGroup)?.removeView(it) }
        dragView = null

        val layerLocation = IntArray(2).also { dragLayer.getLocationOnScreen(it) }
        val dragElevation = resources.getDimension(R.dimen.launcher_drag_elevation)
        val view = ImageView(dragLayer.context).apply {
            if (bitmap != null) {
                setImageBitmap(bitmap)
            } else {
                setImageDrawable(fallbackDrawable)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = 1f
            visibility = View.VISIBLE
            elevation = dragElevation
            translationZ = dragElevation
            pivotX = width / 2f
            pivotY = height / 2f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        dragLayer.addView(view, FrameLayout.LayoutParams(width, height, Gravity.TOP or Gravity.START))
        view.bringToFront()
        val left = (iconLocation[0] - layerLocation[0]).toFloat()
        val top = (iconLocation[1] - layerLocation[1]).toFloat()
        view.translationX = left
        view.translationY = top
        touchOffsetX = (downX - iconLocation[0]).coerceIn(0f, width.toFloat())
        touchOffsetY = (downY - iconLocation[1]).coerceIn(0f, height.toFloat())
        view.animate().scaleX(DRAG_SCALE).scaleY(DRAG_SCALE).setDuration(PRESS_ANIM_MS).start()
        dragView = view
    }

    /** Đưa icon nổi theo ngón tay và kiểm tra có đang ở mép màn hình không. */
    private fun moveDrag(rawX: Float, rawY: Float) {
        val view = dragView ?: return
        lastRawX = rawX
        lastRawY = rawY
        val layerLocation = IntArray(2).also { dragLayer.getLocationOnScreen(it) }
        view.translationX = rawX - touchOffsetX - layerLocation[0]
        view.translationY = rawY - touchOffsetY - layerLocation[1]
        host.onDragMoved(rawX, rawY)
        updateEdgeHover(rawX - layerLocation[0])
    }

    /** Vào vùng mép thì hẹn giờ đổi trang, rời mép thì huỷ. */
    private fun updateEdgeHover(localX: Float) {
        val direction = when {
            localX < edgeWidth -> -1
            localX > dragLayer.width - edgeWidth -> 1
            else -> 0
        }
        if (direction == edgeDirection) return
        edgeDirection = direction
        handler.removeCallbacks(edgeRunnable)
        if (direction != 0) handler.postDelayed(edgeRunnable, EDGE_HOVER_MS)
    }

    /** Đã giữ ở mép đủ lâu: đổi trang. */
    private fun onEdgeTimeout() {
        if (state != State.DRAGGING || edgeDirection == 0) return
        if (host.onEdgeHover(edgeDirection)) {
            // Trang vừa đổi: tính lại vị trí thả, và tiếp tục chuyển nếu vẫn giữ ở mép.
            handler.postDelayed({ if (state == State.DRAGGING) host.onDragMoved(lastRawX, lastRawY) }, PAGE_SETTLE_MS)
            handler.postDelayed(edgeRunnable, EDGE_REPEAT_MS)
        }
    }

    /** Thả icon. Toạ độ NaN nghĩa là cử chỉ bị huỷ, icon về chỗ cũ. */
    private fun drop(rawX: Float, rawY: Float) {
        val source = dragSource ?: return reset()
        handler.removeCallbacks(edgeRunnable)
        edgeDirection = 0
        state = State.SETTLING
        host.onDrop(rawX, rawY)
        dragLayer.doOnPreDraw { settle(source) }
        dragLayer.invalidate()
    }

    /** Icon nổi bay về ô thật rồi biến mất. */
    private fun settle(source: DragSource) {
        val view = dragView ?: return finishDrag(source)
        val target = host.findIconRectOnScreen(source.key)
        if (target == null) {
            view.animate().alpha(0f).setDuration(SETTLE_MS).withEndAction { finishDrag(source) }.start()
            return
        }
        val layerLocation = IntArray(2).also { dragLayer.getLocationOnScreen(it) }
        val scale = if (view.width > 0) target.width().toFloat() / view.width else 1f
        // ImageView co giãn quanh tâm nên cần bù phần chênh lệch kích thước.
        val left = target.left - layerLocation[0] - (view.width - target.width()) / 2f
        val top = target.top - layerLocation[1] - (view.height - target.height()) / 2f
        view.animate()
            .translationX(left)
            .translationY(top)
            .scaleX(scale)
            .scaleY(scale)
            .setDuration(LauncherMotion.SETTLE_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED)
            .withEndAction { finishDrag(source) }
            .start()
    }

    /** Dọn icon nổi và sẵn sàng nhận cử chỉ mới. */
    private fun finishDrag(source: DragSource) {
        host.onDragFinished(source.key)
        dragView?.let { (it.parent as? ViewGroup)?.removeView(it) }
        dragView = null
        dragSource = null
        state = State.IDLE
    }

    /** Bỏ cử chỉ đang chờ; không đụng tới icon đang kéo hoặc đang bay về chỗ. */
    private fun reset() {
        handler.removeCallbacks(longPressRunnable)
        pressSource?.cellView?.animate()?.scaleX(1f)?.scaleY(1f)?.setDuration(PRESS_ANIM_MS)?.start()
        pressSource = null
        longPressFired = false
        if (state != State.DRAGGING && state != State.SETTLING) state = State.IDLE
    }

    private fun distanceFromDown(event: MotionEvent): Float = hypot(event.rawX - downX, event.rawY - downY)

    private companion object {
        const val EDIT_MODE_PRESS_MS = 150L
        const val EDGE_HOVER_MS = 450L
        const val EDGE_REPEAT_MS = 900L
        const val PAGE_SETTLE_MS = 320L
        const val SETTLE_MS = 220L
        const val PRESS_ANIM_MS = 120L
        const val PRESS_SCALE = 1.08f
        const val DRAG_SCALE = 1.15f
        const val SWIPE_RATIO = 1.5f
    }
}
