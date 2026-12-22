package com.phamthang.launcher.ui.controller

import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ActivityLauncherBinding
import com.phamthang.launcher.ui.motion.LauncherMotion

/**
 * Quản lý mép trên và mép dưới màn hình: chừa chỗ cho thanh hệ thống, tai thỏ,
 * và đổi qua lại giữa thanh trạng thái (chế độ thường) với thanh chỉnh sửa (chế độ sửa).
 */
class SystemBarsController(
    private val window: Window,
    private val binding: ActivityLauncherBinding,
    private val isEditMode: () -> Boolean,
) {
    private val resources = binding.root.resources

    /** Lề của thanh hệ thống và tai thỏ, tính cả khi các thanh đang ẩn. */
    private var bars: Insets = Insets.NONE
    private var cutout: Insets = Insets.NONE
    private var statusBarHeight = 0

    /** Chế độ của thanh trên cùng đang áp dụng: null = chưa áp dụng lần nào. */
    private var appliedEditMode: Boolean? = null

    /** Khoảng phải tránh ở mép trên (thanh trạng thái hoặc tai thỏ) và mép dưới (thanh điều hướng), theo px. */
    val topInset: Int get() = maxOf(bars.top, cutout.top)
    val bottomInset: Int get() = bars.bottom

    /** Vẽ tràn viền và bắt đầu theo dõi kích thước thanh hệ thống. */
    fun attach() {
        // Ẩn thanh trạng thái ở chế độ sửa thì cửa sổ vẫn vẽ cả vùng tai thỏ, không bị dời xuống.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLauncher) { _, insets ->
            onInsetsChanged(insets)
            insets
        }
    }

    /** Hệ thống báo kích thước mới của các thanh và tai thỏ (lúc mở, xoay màn hình, đổi kiểu điều hướng). */
    private fun onInsetsChanged(insets: WindowInsetsCompat) {
        // Lấy kích thước thanh hệ thống kể cả khi đang ẩn: ẩn/hiện thanh trạng thái không làm trang nhảy.
        bars = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars())
        cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
        statusBarHeight = maxOf(
            insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars()).top,
            cutout.top,
        )
        val spotlight = binding.spotlightOverlay
        spotlight.setPadding(spotlight.paddingLeft, topInset, spotlight.paddingRight, bottomInset)
        applyEditMode(isEditMode(), force = true)
    }

    /**
     * Chế độ sửa: ẩn thanh trạng thái, thanh chỉnh sửa nằm đúng chỗ đó (vuốt từ mép trên vẫn kéo thanh trạng thái ra tạm).
     * Chế độ thường: ẩn thanh chỉnh sửa, hiện lại thanh trạng thái.
     * Phần trên của trang chỉ đổi khi thanh chỉnh sửa cao hơn thanh trạng thái, nên lưới gần như không nhảy.
     *
     * @param force true để tính lại kích thước dù chế độ không đổi (khi lề hệ thống vừa thay đổi).
     */
    fun applyEditMode(editing: Boolean, force: Boolean = false) {
        val modeChanged = appliedEditMode != editing
        if (!force && !modeChanged) return
        appliedEditMode = editing

        val insetsController = WindowCompat.getInsetsController(window, binding.rootLauncher)
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (editing) {
            insetsController.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            insetsController.show(WindowInsetsCompat.Type.statusBars())
        }

        val editBarHeight = resizeEditBar()
        binding.homeContent.setPadding(bars.left, if (editing) editBarHeight else topInset, bars.right, bars.bottom)
        if (modeChanged) toggleEditBar(editing)
    }

    /** Thanh chỉnh sửa cao bằng thanh trạng thái (tối thiểu đủ chỗ cho nút) và né tai thỏ hai bên. Trả về chiều cao. */
    private fun resizeEditBar(): Int {
        val editBar = binding.editBar
        val height = maxOf(statusBarHeight, resources.getDimensionPixelSize(R.dimen.launcher_edit_bar_min_height))
        val params = editBar.layoutParams
        if (params.height != height) {
            params.height = height
            editBar.layoutParams = params
        }
        val sidePadding = resources.getDimensionPixelSize(R.dimen.launcher_edit_bar_side_padding)
        editBar.setPadding(
            sidePadding + maxOf(bars.left, cutout.left),
            0,
            sidePadding + maxOf(bars.right, cutout.right),
            0,
        )
        return height
    }

    /** Thanh chỉnh sửa hiện dần khi vào chế độ sửa và biến mất ngay khi thoát. */
    private fun toggleEditBar(show: Boolean) {
        val editBar = binding.editBar
        editBar.animate().cancel()
        if (show) {
            editBar.alpha = 0f
            editBar.visibility = View.VISIBLE
            editBar.animate().alpha(1f).setDuration(LauncherMotion.FADE_MS).start()
        } else {
            editBar.visibility = View.GONE
        }
    }
}
