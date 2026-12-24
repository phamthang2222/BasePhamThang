package com.phamthang.base.ui.feature.theme.detail

import android.content.Intent
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityWallpaperDetailBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.dialog.ThemeApplyingDialog
import com.phamthang.base.ui.feature.theme.loadThemeImage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Full-bleed wallpaper preview that applies directly to both Home and Lock screens. */
@AndroidEntryPoint
class WallpaperDetailActivity : BaseActivity<WallpaperDetailVM, ActivityWallpaperDetailBinding>() {

    private var loadedUrl: String? = null
    private val applyingDialog by lazy { ThemeApplyingDialog(this) { viewModel.cancelApply() } }

    override fun createViewModel(): Class<WallpaperDetailVM> = WallpaperDetailVM::class.java

    override fun getViewDataBinding(): ActivityWallpaperDetailBinding =
        ActivityWallpaperDetailBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.btnApply.tap {
            val width = binding.rootLayout.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
            val height = binding.rootLayout.height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
            viewModel.applyWallpaper(width, height)
        }
    }

    override fun bindViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { render(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun applySystemBarInsets() {
        val baseBottomMargin = (BOTTOM_MARGIN_DP * resources.displayMetrics.density).toInt()
        val baseTopPadding = (TOP_PADDING_DP * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.layoutTopBar.updatePadding(top = systemBars.top + baseTopPadding)
            binding.btnApply.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                bottomMargin = baseBottomMargin + systemBars.bottom
            }
            insets
        }
    }

    private fun render(state: WallpaperDetailUiState) {
        when (state) {
            WallpaperDetailUiState.Loading -> {
                binding.progressBar.isVisible = true
                binding.btnApply.isEnabled = false
                binding.btnApply.alpha = DISABLED_ALPHA
            }

            WallpaperDetailUiState.Error -> {
                binding.progressBar.isVisible = false
                binding.btnApply.isEnabled = false
                binding.btnApply.alpha = DISABLED_ALPHA
            }

            is WallpaperDetailUiState.Content -> {
                binding.progressBar.isVisible = false
                if (loadedUrl != state.wallpaper.url) {
                    loadedUrl = state.wallpaper.url
                    binding.ivWallpaper.loadThemeImage(
                        url = state.wallpaper.url,
                        version = state.theme.version,
                        thumbnailUrl = state.wallpaper.thumbnail,
                    )
                }
                binding.btnApply.isEnabled = true
                binding.btnApply.alpha = 1f
                applyingDialog.render(state.applyProgress)
            }
        }
    }

    private fun handleEvent(event: WallpaperDetailEvent) {
        when (event) {
            is WallpaperDetailEvent.ShowMessage -> toast(getString(event.messageRes))
            WallpaperDetailEvent.AppliedAndFinish -> {
                setResult(RESULT_OK, Intent().putExtra(ThemeNavArgs.RESULT_APPLIED, true))
                finish()
            }
        }
    }

    private companion object {
        const val DISABLED_ALPHA = 0.6f
        const val BOTTOM_MARGIN_DP = 20
        const val TOP_PADDING_DP = 12
    }
}
