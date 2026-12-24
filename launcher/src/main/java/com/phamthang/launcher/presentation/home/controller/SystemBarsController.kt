package com.phamthang.launcher.presentation.home.controller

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
import com.phamthang.launcher.presentation.motion.LauncherMotion

/**
 * Quản lý mép trên và mép dưới màn hình: chừa chỗ cho thanh hệ thống, tai thỏ,
 * đổi qua lại giữa thanh trạng thái (chế độ thường) với thanh chỉnh sửa (chế độ sửa) hoặc thanh chọn (chế độ chọn),
 * và ẩn thanh điều hướng nếu người dùng chọn Hide navigation.
 */
internal class SystemBarsController(
    private val window: Window,
    private val binding: ActivityLauncherBinding,
    private val topBar: () -> TopBar,
) {
    /** Thanh đang nằm ở mép trên màn hình. */
    enum class TopBar { STATUS, EDIT, SELECT }

    private val resources = binding.root.resources

    /** Lề của thanh hệ thống và tai thỏ, tính cả khi các thanh đang ẩn. */
    private var bars: Insets = Insets.NONE
    private var cutout: Insets = Insets.NONE
    private var statusBarHeight = 0

    /** Thanh trên cùng đang áp dụng: null = chưa áp dụng lần nào. */
    private var appliedTopBar: TopBar? = null

    /** Đang ẩn thanh điều hướng theo cài đặt Hide navigation. */
    private var isNavigationHidden = false

    /** Khoảng phải tránh ở mép trên (thanh trạng thái hoặc tai thỏ) và mép dưới (thanh điều hướng, 0 khi đang ẩn), theo px. */
    val topInset: Int get() = maxOf(bars.top, cutout.top)
    val bottomInset: Int get() = if (isNavigationHidden) 0 else bars.bottom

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
        applySpotlightPadding()
        applyTopBar(topBar(), force = true)
    }

    /**
     * Ẩn hoặc hiện lại thanh điều hướng dưới cùng, chỉ trong màn Home. Khi ẩn, Dock hạ xuống lấp chỗ của thanh;
     * vuốt từ mép dưới lên thì thanh hiện tạm rồi tự ẩn. Thanh trạng thái không bị ảnh hưởng.
     */
    fun setNavigationHidden(hidden: Boolean) {
        if (isNavigationHidden == hidden) return
        isNavigationHidden = hidden
        if (hidden) {
            insetsController().hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            insetsController().show(WindowInsetsCompat.Type.navigationBars())
        }
        applySpotlightPadding()
        applyTopBar(topBar(), force = true)
    }

    /** Lớp tìm kiếm phủ kín màn hình nên tự chừa chỗ cho hai mép. */
    private fun applySpotlightPadding() {
        val spotlight = binding.spotlightOverlay
        spotlight.setPadding(spotlight.paddingLeft, topInset, spotlight.paddingRight, bottomInset)
    }

    /** Nơi ẩn / hiện thanh hệ thống; thanh đang ẩn thì vuốt từ mép màn hình để hiện tạm. */
    private fun insetsController(): WindowInsetsControllerCompat =
        WindowCompat.getInsetsController(window, binding.rootLauncher).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

    /**
     * Chế độ sửa hoặc chọn: ẩn thanh trạng thái, thanh của chế độ đó nằm đúng chỗ (vuốt từ mép trên vẫn kéo thanh trạng thái ra tạm).
     * Chế độ thường: ẩn các thanh đó, hiện lại thanh trạng thái.
     * Phần trên của trang chỉ đổi khi thanh mới cao hơn thanh trạng thái, nên lưới gần như không nhảy.
     *
     * @param force true để tính lại kích thước dù chế độ không đổi (khi lề hệ thống vừa thay đổi).
     */
    fun applyTopBar(topBar: TopBar, force: Boolean = false) {
        val modeChanged = appliedTopBar != topBar
        if (!force && !modeChanged) return
        appliedTopBar = topBar

        val replacesStatusBar = topBar != TopBar.STATUS
        if (replacesStatusBar) {
            insetsController().hide(WindowInsetsCompat.Type.statusBars())
        } else {
            insetsController().show(WindowInsetsCompat.Type.statusBars())
        }

        val barHeight = listOf(binding.editBar, binding.selectBar).maxOf(::resizeBar)
        binding.homeContent.setPadding(bars.left, if (replacesStatusBar) barHeight else topInset, bars.right, bottomInset)
        if (modeChanged) {
            toggleBar(binding.editBar, topBar == TopBar.EDIT)
            toggleBar(binding.selectBar, topBar == TopBar.SELECT)
        }
    }

    /** Thanh chỉnh sửa và thanh chọn cao bằng thanh trạng thái (tối thiểu đủ chỗ cho nút) và né tai thỏ hai bên. Trả về chiều cao. */
    private fun resizeBar(bar: View): Int {
        val height = maxOf(statusBarHeight, resources.getDimensionPixelSize(R.dimen.launcher_edit_bar_min_height))
        val params = bar.layoutParams
        if (params.height != height) {
            params.height = height
            bar.layoutParams = params
        }
        val sidePadding = resources.getDimensionPixelSize(R.dimen.launcher_edit_bar_side_padding)
        bar.setPadding(
            sidePadding + maxOf(bars.left, cutout.left),
            0,
            sidePadding + maxOf(bars.right, cutout.right),
            0,
        )
        return height
    }

    /** Thanh hiện dần khi vào chế độ của nó và biến mất ngay khi thoát. */
    private fun toggleBar(bar: View, show: Boolean) {
        bar.animate().cancel()
        if (show) {
            bar.alpha = 0f
            bar.visibility = View.VISIBLE
            bar.animate().alpha(1f).setDuration(LauncherMotion.FADE_MS).start()
        } else {
            bar.visibility = View.GONE
        }
    }
}
