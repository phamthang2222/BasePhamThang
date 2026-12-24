package com.phamthang.launcher.presentation.home.controller

import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import androidx.core.view.children
import androidx.core.view.isVisible
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ActivityLauncherBinding
import com.phamthang.launcher.presentation.motion.LauncherMotion

/**
 * Viên thuốc nằm trên Dock. Bình thường là nút "Tìm kiếm"; khi đang vuốt trang, đang sửa hoặc đang kéo icon
 * thì đổi thành các chấm trang. Ở Thư viện ứng dụng thì cả vùng Dock đã ẩn.
 *
 * @param keepDots true khi phải luôn hiện chấm trang (đang sửa hoặc đang kéo icon).
 */
internal class SearchPillController(
    private val binding: ActivityLauncherBinding,
    private val pager: HomePagerController,
    private val keepDots: () -> Boolean,
    onSearchClick: () -> Unit,
) {
    private val dots = binding.pageIndicator
    private val handler = Handler(Looper.getMainLooper())

    /** Đang vuốt trang, hoặc vừa vuốt xong chưa lâu. */
    private var recentlyScrolled = false
    private val showSearchRunnable = Runnable {
        recentlyScrolled = false
        renderMode()
    }

    init {
        binding.searchPill.setOnClickListener { if (!dots.isVisible) onSearchClick() }
    }

    /** Vẽ lại số chấm, chấm của trang đang xem, và chọn hiện chấm hay chữ "Tìm kiếm". */
    fun render() {
        if (dots.childCount != pager.adapter.itemCount) recreateDots(pager.adapter.itemCount)
        dots.children.forEachIndexed { index, dot ->
            dot.setBackgroundResource(
                if (index == pager.currentPage) R.drawable.bg_launcher_dot_active else R.drawable.bg_launcher_dot_inactive
            )
        }
        renderMode()
    }

    /** Bắt đầu vuốt thì hiện chấm trang ngay; dừng rồi thì giữ thêm một lúc mới trả lại chữ "Tìm kiếm". */
    fun onScrollStateChanged(idle: Boolean) {
        handler.removeCallbacks(showSearchRunnable)
        if (idle) {
            handler.postDelayed(showSearchRunnable, DOTS_HOLD_MS)
        } else {
            recentlyScrolled = true
            renderMode()
        }
    }

    /** Chọn giữa chấm trang và chữ "Tìm kiếm"; chỉ chạy hiệu ứng khi thật sự đổi. */
    fun renderMode() {
        val showDots = recentlyScrolled || keepDots()
        binding.searchPill.isClickable = !showDots
        if (dots.isVisible == showDots) return
        val (shown, hidden) = if (showDots) dots to binding.pillSearch else binding.pillSearch to dots
        hidden.visibility = View.GONE
        shown.alpha = 0f
        shown.visibility = View.VISIBLE
        shown.animate().alpha(1f).setDuration(LauncherMotion.FADE_MS).setInterpolator(LauncherMotion.STANDARD).start()
    }

    /** Huỷ việc đang hẹn giờ; gọi khi Activity bị huỷ. */
    fun release() = handler.removeCallbacks(showSearchRunnable)

    /** Tạo lại [count] chấm, mỗi trang một chấm. */
    private fun recreateDots(count: Int) {
        dots.removeAllViews()
        val size = dots.resources.getDimensionPixelSize(R.dimen.launcher_page_dot_size)
        val margin = dots.resources.getDimensionPixelSize(R.dimen.launcher_page_dot_margin)
        repeat(count) {
            val params = LinearLayout.LayoutParams(size, size).apply {
                marginStart = margin
                marginEnd = margin
            }
            dots.addView(View(dots.context), params)
        }
    }

    private companion object {
        /** Giữ chấm trang thêm một lúc sau khi vuốt xong rồi mới hiện lại chữ Tìm kiếm. */
        const val DOTS_HOLD_MS = 1200L
    }
}
