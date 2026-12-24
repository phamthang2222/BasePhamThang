package com.phamthang.launcher.presentation.home.controller

import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.core.view.children
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ActivityLauncherBinding
import com.phamthang.launcher.presentation.glass.GlassView
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.PageTransition
import com.phamthang.launcher.presentation.home.adapter.HomePagerAdapter
import com.phamthang.launcher.presentation.motion.PageTransitions

/**
 * Điều khiển phần vuốt trang: các trang Home, hiệu ứng chuyển trang, và việc Dock trượt xuống
 * nhường chỗ khi vuốt sang Thư viện ứng dụng (trang cuối cùng).
 */
internal class HomePagerController(
    private val binding: ActivityLauncherBinding,
    val adapter: HomePagerAdapter,
    private val isDragging: () -> Boolean,
    private val listener: Listener,
) {

    /** Những thay đổi mà màn Home cần biết. */
    interface Listener {
        /** Đã chuyển sang trang khác. */
        fun onPageSelected()

        /** Bắt đầu trượt ([idle] = false) hoặc trang vừa đứng yên hẳn ([idle] = true). */
        fun onScrollStateChanged(idle: Boolean)

        /** Vùng đặt icon đổi chiều cao: cần tính lại cỡ icon. */
        fun onPageAreaResized()
    }

    private val pager = binding.vpPages
    private val handler = Handler(Looper.getMainLooper())

    /** RecyclerView bên trong ViewPager2, chứa view của từng trang. */
    private val pageContainer: RecyclerView? get() = pager.getChildAt(0) as? RecyclerView

    private var transition = PageTransition.DEFAULT

    /** Đang vuốt với hiệu ứng 3D/alpha: các trang được vẽ qua hardware layer để GPU chỉ biến đổi một ảnh có sẵn. */
    private var pageLayersEnabled = false

    /** 0 = đang ở trang Home, 1 = đang ở Thư viện; ở giữa khi đang vuốt. -1 = chưa áp dụng lần nào. */
    private var libraryProgress = -1f

    /** Trang cần quay lại sau khi chạy thử hiệu ứng, và việc đang hẹn giờ của lần chạy thử đó. */
    private var previewStartPage = 0
    private val previewBackRunnable = Runnable { if (!isDragging()) showPage(previewStartPage) }

    val currentPage: Int get() = pager.currentItem

    /** Trang đã đứng yên. Chỉ nhận nhấn giữ và tính chỗ thả khi giá trị này là true. */
    var isIdle = true
        private set

    /** Đang ở một trang Home, không phải Thư viện ứng dụng. */
    val isOnHomePage: Boolean get() = currentPage < adapter.homePageCount

    init {
        setupPager()
        setupDock()
        applyLibraryProgress(0f)
    }

    /** Gắn adapter và theo dõi việc vuốt trang. */
    private fun setupPager() {
        pager.adapter = adapter
        pager.offscreenPageLimit = 1
        // Gắn lại trang ngay trên view cũ, không có hiệu ứng thay thế.
        pageContainer?.itemAnimator = null
        pager.setPageTransformer(createTransformer(transition))
        pager.onHeightChanged { listener.onPageAreaResized() }
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                // Rời trang Thư viện thì thoát chế độ tìm kiếm (giống iOS).
                if (position < adapter.homePageCount) adapter.exitLibrarySearch()
                listener.onPageSelected()
            }

            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) =
                applyLibraryProgress(libraryProgressAt(position, positionOffset))

            override fun onPageScrollStateChanged(state: Int) {
                isIdle = state == ViewPager2.SCROLL_STATE_IDLE
                setPageLayersEnabled(!isIdle && transition != PageTransition.DEFAULT)
                listener.onScrollStateChanged(isIdle)
            }
        })
    }

    /** Dock là lưới một hàng; chiều cao Dock đổi thì chừa lại đáy trang. */
    private fun setupDock() {
        binding.homeContent.setTag(R.id.launcher_glass_frame, true)
        binding.dockCells.configure(columns = HomeLayout.DOCK_SIZE, rows = 1)
        // Dock nằm đè lên trang: chừa đáy trang Home đúng bằng chiều cao Dock để icon không bị che.
        binding.dockArea.onHeightChanged { height ->
            adapter.setPageBottomInset(height)
            applyLibraryProgress(libraryProgress.coerceAtLeast(0f), force = true)
            listener.onPageAreaResized()
        }
    }

    /** Chuyển tới trang [page]; [smooth] = false thì nhảy ngay, không trượt. */
    fun showPage(page: Int, smooth: Boolean = true) = pager.setCurrentItem(page, smooth)

    /** Khoá vuốt trang trong lúc kéo icon. */
    fun setSwipeEnabled(enabled: Boolean) {
        pager.isUserInputEnabled = enabled
    }

    /** Đổi hiệu ứng khi vuốt trang. */
    fun setTransition(newTransition: PageTransition) {
        if (newTransition == transition) return
        transition = newTransition
        pager.setPageTransformer(createTransformer(newTransition))
    }

    /** Chạy thử hiệu ứng vừa chọn trên màn Home thật: sang trang bên cạnh rồi quay lại. */
    fun previewTransition() {
        val startPage = currentPage
        val target = if (startPage + 1 < adapter.itemCount) startPage + 1 else startPage - 1
        if (target < 0) return
        previewStartPage = startPage
        handler.removeCallbacks(previewBackRunnable)
        handler.postDelayed({
            if (isDragging()) return@postDelayed
            showPage(target)
            handler.postDelayed(previewBackRunnable, PREVIEW_HOLD_MS)
        }, PREVIEW_DELAY_MS)
    }

    /** Huỷ mọi việc đang hẹn giờ; gọi khi Activity bị huỷ. */
    fun release() = handler.removeCallbacksAndMessages(null)

    /** Hiệu ứng chuyển trang; trong lúc vuốt thì bật hardware layer cho trang (xem [setPageLayersEnabled]). */
    private fun createTransformer(transition: PageTransition) = ViewPager2.PageTransformer { page, position ->
        PageTransitions.apply(transition, page, position)
        if (pageLayersEnabled && page.layerType != View.LAYER_TYPE_HARDWARE) {
            page.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
    }

    /**
     * Flip, Zoom in, Fade xoay/thu nhỏ/làm mờ cả trang: không có layer thì mỗi khung hình phải vẽ lại
     * mọi icon (và vẽ qua bộ đệm phụ khi đổi alpha). Bật layer chỉ khi đang vuốt rồi tắt ngay để đỡ tốn bộ nhớ.
     */
    private fun setPageLayersEnabled(enabled: Boolean) {
        if (enabled == pageLayersEnabled) return
        pageLayersEnabled = enabled
        val type = if (enabled) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE
        pageContainer?.children?.forEach { page -> if (page.layerType != type) page.setLayerType(type, null) }
    }

    /** Đổi vị trí cuộn của ViewPager2 thành mức độ đã vào Thư viện (0..1). */
    private fun libraryProgressAt(position: Int, offset: Float): Float {
        val libraryIndex = adapter.homePageCount
        return when {
            position >= libraryIndex -> 1f
            position == libraryIndex - 1 -> offset
            else -> 0f
        }
    }

    /**
     * Vuốt sang Thư viện: nền Thư viện hiện dần, Dock và viên thuốc Tìm kiếm trượt xuống rồi ẩn,
     * để Thư viện dùng cả chiều cao màn hình (giống iOS).
     */
    private fun applyLibraryProgress(progress: Float, force: Boolean = false) {
        if (!force && progress == libraryProgress) return
        libraryProgress = progress
        val dock = binding.dockArea
        dock.translationY = progress * (dock.height + binding.homeContent.paddingBottom)
        dock.alpha = 1f - progress
        dock.visibility = if (progress >= 1f) View.INVISIBLE else View.VISIBLE
        val backdrop = binding.libraryBackdrop
        backdrop.alpha = progress
        backdrop.visibility = if (progress <= 0f) View.INVISIBLE else View.VISIBLE
        if (progress == 0f) GlassView.invalidateAll(dock)
    }

    private fun View.onHeightChanged(action: (height: Int) -> Unit) {
        addOnLayoutChangeListener { view, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) action(view.height)
        }
    }

    private companion object {
        /** Chạy thử hiệu ứng: chờ bảng chọn đóng, giữ ở trang bên cạnh một lúc rồi quay lại. */
        const val PREVIEW_DELAY_MS = 250L
        const val PREVIEW_HOLD_MS = 700L
    }
}
