package com.phamthang.launcher.presentation.home.controller

import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ActivityLauncherBinding
import com.phamthang.launcher.presentation.glass.HomeBlurController
import com.phamthang.launcher.presentation.glass.OverlayStyle
import com.phamthang.launcher.presentation.home.contract.LauncherHost
import com.phamthang.launcher.presentation.home.library.LibrarySearchAdapter
import com.phamthang.launcher.presentation.motion.LauncherMotion
import com.phamthang.launcher.domain.logic.LibrarySearchIndex

/**
 * Màn tìm kiếm mở khi vuốt xuống ở Home hoặc chạm viên thuốc "Tìm kiếm".
 * Giao diện giống tìm kiếm của Thư viện: ô nhập trắng, nút Huỷ và danh sách app A–Z.
 */
internal class SpotlightController(
    private val binding: ActivityLauncherBinding,
    private val blurController: HomeBlurController,
    private val host: LauncherHost,
) {
    private val overlay = binding.spotlightOverlay
    private val input = binding.edtSpotlight
    private val resultList = binding.rvSpotlight
    private val adapter = LibrarySearchAdapter(host)
    private val inputMethodManager: InputMethodManager? =
        overlay.context.getSystemService(InputMethodManager::class.java)

    val isShowing: Boolean get() = overlay.isVisible

    init {
        resultList.layoutManager = LinearLayoutManager(overlay.context)
        resultList.adapter = adapter
        input.doAfterTextChanged {
            renderResults(it?.toString().orEmpty())
            resultList.scrollToPosition(0)
        }
        // Kéo danh sách thì ẩn bàn phím để xem được nhiều app hơn, giống Thư viện.
        resultList.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) hideKeyboard()
            }
        })
        binding.btnCancelSpotlight.setOnClickListener { hide() }
        overlay.setOnClickListener { hide() }
    }

    /** Mở tìm kiếm với ô nhập trống, làm mờ màn Home phía sau và bật bàn phím. */
    fun show() {
        if (isShowing) return
        input.setText("")
        renderResults("")
        // Phía sau đã có lớp chụp màn hình làm mờ; không đọc được hình nền thì lớp phủ tự vẽ ảnh nền mờ.
        overlay.backdropAlpha = OverlayStyle.scrimBackdropAlpha(blurController)
        overlay.alpha = 0f
        overlay.visibility = View.VISIBLE
        overlay.animate().alpha(1f).setDuration(LauncherMotion.OVERLAY_IN_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED).start()
        // Nội dung trượt nhẹ xuống khi hiện, giống iOS.
        overlay.getChildAt(0)?.let { content ->
            content.translationY = -overlay.resources.getDimension(R.dimen.launcher_spotlight_slide)
            content.animate().translationY(0f).setDuration(LauncherMotion.OVERLAY_IN_MS)
                .setInterpolator(LauncherMotion.EMPHASIZED).start()
        }
        blurController.setBlurred(overlay, true)
        input.requestFocus()
        inputMethodManager?.showSoftInput(input, 0)
    }

    /** Đóng tìm kiếm và bàn phím, trả lại màn Home rõ nét. */
    fun hide() {
        hideKeyboard()
        overlay.animate().alpha(0f).setDuration(LauncherMotion.OVERLAY_OUT_MS)
            .setInterpolator(LauncherMotion.EXIT)
            .withEndAction { overlay.visibility = View.GONE }
            .start()
        blurController.setBlurred(overlay, false)
    }

    /** Ô trống thì hiện mọi app theo A–Z, có chữ thì lọc theo tên. */
    private fun renderResults(query: String) {
        val results = host.searchLibraryApps(query)
        binding.tvSpotlightEmpty.isVisible = results.isEmpty()
        adapter.submit(LibrarySearchIndex.build(results, { it.label }))
    }

    private fun hideKeyboard() {
        inputMethodManager?.hideSoftInputFromWindow(input.windowToken, 0)
    }
}
