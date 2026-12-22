package com.phamthang.base.ui.feature.theme.detail

import android.content.Intent
import android.net.Uri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityWidgetDetailBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.launcher.model.WidgetSize
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Widget preview screen with size badge and direct Apply action adding to launcher page 0. */
@AndroidEntryPoint
class WidgetDetailActivity : BaseActivity<WidgetDetailVM, ActivityWidgetDetailBinding>() {

    private var loadedAssetPath: String? = null

    override fun createViewModel(): Class<WidgetDetailVM> = WidgetDetailVM::class.java

    override fun getViewDataBinding(): ActivityWidgetDetailBinding =
        ActivityWidgetDetailBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.btnApply.tap { viewModel.applyWidget() }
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
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top, bottom = systemBars.bottom)
            insets
        }
    }

    private fun render(state: WidgetDetailUiState) {
        when (state) {
            WidgetDetailUiState.Loading -> {
                binding.progressBar.isVisible = true
                binding.cardWidgetOuter.isVisible = false
                binding.btnApply.isEnabled = false
                binding.btnApply.alpha = DISABLED_ALPHA
            }

            WidgetDetailUiState.Error -> {
                binding.progressBar.isVisible = false
                binding.cardWidgetOuter.isVisible = false
                binding.btnApply.isEnabled = false
                binding.btnApply.alpha = DISABLED_ALPHA
            }

            is WidgetDetailUiState.Content -> {
                binding.progressBar.isVisible = state.isApplying
                binding.cardWidgetOuter.isVisible = true
                binding.tvTitle.text = state.widget.name
                binding.tvSizeBadge.setText(sizeLabelRes(state.widget.size))
                if (loadedAssetPath != state.widget.previewAssetPath) {
                    loadedAssetPath = state.widget.previewAssetPath
                    Glide.with(binding.ivWidgetPreview)
                        .load(Uri.parse("file:///android_asset/${state.widget.previewAssetPath}"))
                        .into(binding.ivWidgetPreview)
                }
                binding.btnApply.isEnabled = !state.isApplying
                binding.btnApply.alpha = if (state.isApplying) DISABLED_ALPHA else 1f
            }
        }
    }

    private fun sizeLabelRes(size: WidgetSize): Int = when (size) {
        WidgetSize.SMALL -> R.string.theme_widget_size_small
        WidgetSize.MEDIUM -> R.string.theme_widget_size_medium
        WidgetSize.LARGE -> R.string.theme_widget_size_large
    }

    private fun handleEvent(event: WidgetDetailEvent) {
        when (event) {
            is WidgetDetailEvent.ShowMessage -> toast(getString(event.messageRes))
            WidgetDetailEvent.AppliedAndFinish -> {
                setResult(RESULT_OK, Intent().putExtra(ThemeNavArgs.RESULT_APPLIED, true))
                finish()
            }
        }
    }

    private companion object {
        const val DISABLED_ALPHA = 0.6f
    }
}
