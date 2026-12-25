package com.phamthang.base.ui.default_ui.setup

import android.view.View
import androidx.activity.viewModels
import androidx.core.view.doOnLayout
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.common.extension.collectLifecycleFlow
import com.phamthang.base.common.extension.tap
import com.phamthang.base.databinding.ActivitySetupBinding
import com.phamthang.launcher.presentation.motion.LauncherMotion
import com.phamthang.launcher.ui.LauncherActivity
import dagger.hilt.android.AndroidEntryPoint

/**
 * Màn Setup "Hello": nền là hình nền vừa đặt, chữ "Hello" theo ngôn ngữ đã chọn, tự viết theo nét như iOS.
 * Trong lúc chữ chạy, Launcher được chuẩn bị ở nền; xong thì hiện nút "Trải nghiệm ngay".
 * Hiện ở lần cài đặt đầu tiên, và mỗi lần mở app khi app chưa là launcher mặc định.
 */
@AndroidEntryPoint
class SetupActivity : BaseActivity<ActivitySetupBinding>() {

    private val viewModel: SetupViewModel by viewModels()
    private var buttonShown = false

    override fun getViewBinding(): ActivitySetupBinding = ActivitySetupBinding.inflate(layoutInflater)

    override fun initView() {
        animateHello()
        binding.root.doOnLayout { root -> viewModel.start(root.width, root.height) }
        binding.btnTryNow.tap { openLauncher() }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state ->
            state.background?.let { bitmap ->
                if (binding.ivBackground.drawable == null) {
                    binding.ivBackground.setImageBitmap(bitmap)
                    binding.ivBackground.alpha = 0f
                    binding.ivBackground.animate().alpha(1f).setDuration(BACKGROUND_FADE_MS).start()
                }
            }
            if (state.isReady) showTryNow()
        }
    }

    private fun animateHello() {
        // Chữ "Hello" tự viết theo nét như iOS; nếu máy tắt hiệu ứng động thì hiện ngay.
        binding.helloStroke.play(HELLO_DELAY_MS)
        binding.layoutPreparing.alpha = 0f
        binding.layoutPreparing.animate().alpha(1f).setStartDelay(PREPARING_DELAY_MS)
            .setDuration(FADE_MS).start()
    }

    private fun showTryNow() {
        if (buttonShown) return
        buttonShown = true
        binding.layoutPreparing.animate().cancel()
        binding.layoutPreparing.animate().alpha(0f).setStartDelay(0).setDuration(FADE_MS)
            .withEndAction { binding.layoutPreparing.visibility = View.GONE }.start()
        val density = resources.displayMetrics.density
        binding.btnTryNow.visibility = View.VISIBLE
        binding.btnTryNow.alpha = 0f
        binding.btnTryNow.translationY = BUTTON_START_OFFSET_DP * density
        binding.btnTryNow.animate().alpha(1f).translationY(0f)
            .setStartDelay(FADE_MS).setDuration(BUTTON_IN_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED).start()
    }

    private fun openLauncher() {
        appPreferences.isLauncherSetupDone = true
        appPreferences.isFirstOpenApp = false
        showActivity(LauncherActivity::class.java, null)
        finishAffinity()
    }

    private companion object {
        const val HELLO_DELAY_MS = 250L
        const val PREPARING_DELAY_MS = 1_200L
        const val FADE_MS = 220L
        const val BUTTON_IN_MS = 360L
        const val BUTTON_START_OFFSET_DP = 16f
        const val BACKGROUND_FADE_MS = 300L
    }
}
