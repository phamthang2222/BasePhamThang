package com.phamthang.base.ui.feature.theme.detail

import android.content.Intent
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.common.extension.tap
import com.phamthang.base.common.extension.toast
import com.phamthang.base.databinding.ActivityWidgetDetailBinding
import com.phamthang.base.ui.feature.theme.detail.adapter.WidgetPreviewAdapter
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.dialog.ThemeApplyingDialog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Xem trước cả bộ widget của một theme; nút Apply đổi giao diện mọi widget tương ứng đang có trên Home. */
@AndroidEntryPoint
class WidgetDetailActivity : BaseActivity<ActivityWidgetDetailBinding>() {

    private val viewModel: WidgetDetailVM by viewModels()

    private val widgetAdapter = WidgetPreviewAdapter()
    private val applyingDialog by lazy { ThemeApplyingDialog(this) { viewModel.cancelApply() } }

    override fun getViewBinding(): ActivityWidgetDetailBinding =
        ActivityWidgetDetailBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvWidgets.apply {
            layoutManager = widgetAdapter.createLayoutManager(this@WidgetDetailActivity)
            adapter = widgetAdapter
        }
        binding.btnApply.tap { viewModel.applyWidgets() }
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
        binding.progressBar.isVisible = state is WidgetDetailUiState.Loading
        binding.tvError.isVisible = state is WidgetDetailUiState.Error
        binding.rvWidgets.isVisible = state is WidgetDetailUiState.Content
        val isReady = state is WidgetDetailUiState.Content
        binding.btnApply.isEnabled = isReady
        binding.btnApply.alpha = if (isReady) 1f else DISABLED_ALPHA
        if (state is WidgetDetailUiState.Content) {
            binding.tvTitle.text = state.theme.name
            widgetAdapter.submitList(state.widgets)
            applyingDialog.render(state.applyProgress)
        }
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
