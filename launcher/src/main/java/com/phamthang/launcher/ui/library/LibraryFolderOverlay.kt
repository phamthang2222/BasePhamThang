package com.phamthang.launcher.ui.library

import android.annotation.SuppressLint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.recyclerview.widget.GridLayoutManager
import com.phamthang.launcher.databinding.ViewLauncherLibraryFolderBinding
import com.phamthang.launcher.glass.HomeBlurController
import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.ui.LauncherHost
import com.phamthang.launcher.ui.LibraryItem
import com.phamthang.launcher.ui.adapter.AppIconAdapter
import com.phamthang.launcher.ui.motion.LauncherMotion
import kotlin.math.abs

/**
 * Folder của một box trong Thư viện ứng dụng (giống iOS): tên box chữ lớn và lưới toàn bộ app,
 * phía sau là Thư viện bị làm mờ thêm và tối đi.
 *
 * Mở bằng hiệu ứng phóng ra từ vị trí box; đóng khi chạm ra ngoài, vuốt xuống, bấm Back hoặc mở app.
 */
class LibraryFolderOverlay(
    private val binding: ViewLauncherLibraryFolderBinding,
    private val blurController: HomeBlurController,
    host: LauncherHost,
) {
    private val adapter = AppIconAdapter(host, allowEditBadge = false)

    /** Box đang mở; dùng để thu folder về đúng chỗ khi đóng. */
    private var anchor: View? = null

    val isShowing: Boolean get() = binding.root.visibility == View.VISIBLE

    init {
        binding.rvFolder.layoutManager = GridLayoutManager(binding.root.context, HomeLayout.LIST_COLUMNS)
        binding.rvFolder.adapter = adapter
        setupDismissGestures()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDismissGestures() {
        val minFling = binding.root.resources.displayMetrics.density * MIN_FLING_DP_PER_S
        val detector = GestureDetector(binding.root.context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                dismiss()
                return true
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (velocityY > minFling && velocityY > abs(velocityX)) {
                    dismiss()
                    return true
                }
                return false
            }
        })
        // Chỉ nhận chạm vào vùng trống (ngoài lưới icon), lưới icon tự xử lý chạm của nó.
        binding.root.setOnTouchListener { _, event -> detector.onTouchEvent(event) }
    }

    /**
     * Mở folder cho [box]. [backdropAlpha]: độ đậm ảnh nền mờ tự vẽ (0 khi hệ thống đã tự làm mờ hình nền).
     * [topInset]/[bottomInset]: khoảng tránh thanh trạng thái và thanh điều hướng.
     */
    fun show(box: LibraryItem.Box, anchor: View, backdropAlpha: Float, topInset: Int, bottomInset: Int) {
        if (isShowing) return
        this.anchor = anchor
        val root = binding.root
        binding.tvFolderTitle.text = box.title
        adapter.submit(box.apps)
        binding.rvFolder.scrollToPosition(0)
        root.backdropAlpha = backdropAlpha
        binding.folderContent.setPadding(
            binding.folderContent.paddingLeft,
            topInset,
            binding.folderContent.paddingRight,
            bottomInset,
        )

        root.animate().cancel()
        binding.folderContent.animate().cancel()
        root.alpha = 0f
        root.visibility = View.VISIBLE
        root.animate().alpha(1f).setDuration(LauncherMotion.OVERLAY_IN_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED).start()

        // Nội dung phóng ra từ tâm box.
        root.post {
            val content = binding.folderContent
            setPivotAt(anchor)
            content.scaleX = OPEN_SCALE
            content.scaleY = OPEN_SCALE
            content.alpha = 0f
            content.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(LauncherMotion.SETTLE_MS)
                .setInterpolator(LauncherMotion.EMPHASIZED)
                .start()
        }
        blurController.setBlurred(this, true)
    }

    fun dismiss(animate: Boolean = true) {
        if (!isShowing) return
        val root = binding.root
        val content = binding.folderContent
        blurController.setBlurred(this, false)
        if (!animate) {
            root.animate().cancel()
            content.animate().cancel()
            hideNow()
            return
        }
        anchor?.let { setPivotAt(it) }
        content.animate().scaleX(OPEN_SCALE).scaleY(OPEN_SCALE).alpha(0f)
            .setDuration(LauncherMotion.OVERLAY_OUT_MS)
            .setInterpolator(LauncherMotion.EXIT)
            .start()
        root.animate().alpha(0f).setDuration(LauncherMotion.OVERLAY_OUT_MS)
            .setInterpolator(LauncherMotion.EXIT)
            .withEndAction { hideNow() }
            .start()
    }

    private fun hideNow() {
        binding.root.visibility = View.GONE
        binding.root.alpha = 1f
        binding.folderContent.scaleX = 1f
        binding.folderContent.scaleY = 1f
        binding.folderContent.alpha = 1f
        anchor = null
    }

    /** Đặt tâm phóng to/thu nhỏ của nội dung folder trùng tâm [anchor] trên màn hình. */
    private fun setPivotAt(anchor: View) {
        val content = binding.folderContent
        val anchorLocation = IntArray(2).also { anchor.getLocationOnScreen(it) }
        val contentLocation = IntArray(2).also { content.getLocationOnScreen(it) }
        content.pivotX = (anchorLocation[0] - contentLocation[0] + anchor.width / 2f)
        content.pivotY = (anchorLocation[1] - contentLocation[1] + anchor.height / 2f)
    }

    private companion object {
        const val OPEN_SCALE = 0.5f
        const val MIN_FLING_DP_PER_S = 600f
    }
}
