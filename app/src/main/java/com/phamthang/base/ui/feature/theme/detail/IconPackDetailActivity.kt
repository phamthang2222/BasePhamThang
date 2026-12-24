package com.phamthang.base.ui.feature.theme.detail

import android.content.Intent
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityIconPackDetailBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.detail.adapter.IconPreviewAdapter
import com.phamthang.base.ui.feature.theme.dialog.ThemeApplyingDialog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Icon Pack preview screen showing every icon of the pack with fallback note and direct Apply button. */
@AndroidEntryPoint
class IconPackDetailActivity : BaseActivity<IconPackDetailVM, ActivityIconPackDetailBinding>() {

    private val iconAdapter = IconPreviewAdapter()
    private val applyingDialog by lazy { ThemeApplyingDialog(this) { viewModel.cancelApply() } }

    override fun createViewModel(): Class<IconPackDetailVM> = IconPackDetailVM::class.java

    override fun getViewDataBinding(): ActivityIconPackDetailBinding =
        ActivityIconPackDetailBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvIcons.apply {
            layoutManager = GridLayoutManager(this@IconPackDetailActivity, ICON_COLUMNS)
            adapter = iconAdapter
            setHasFixedSize(true)
        }
        binding.btnApply.tap { viewModel.applyIconPack() }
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

    private fun render(state: IconPackDetailUiState) {
        when (state) {
            IconPackDetailUiState.Loading -> {
                binding.progressBar.isVisible = true
                binding.rvIcons.isVisible = false
                binding.tvFallbackNote.isVisible = false
                binding.btnApply.isEnabled = false
                binding.btnApply.alpha = DISABLED_ALPHA
            }

            IconPackDetailUiState.Error -> {
                binding.progressBar.isVisible = false
                binding.rvIcons.isVisible = false
                binding.tvFallbackNote.isVisible = true
                binding.tvFallbackNote.setText(R.string.theme_apply_failed)
                binding.btnApply.isEnabled = false
                binding.btnApply.alpha = DISABLED_ALPHA
            }

            is IconPackDetailUiState.Content -> {
                binding.progressBar.isVisible = false
                binding.rvIcons.isVisible = true
                binding.tvFallbackNote.isVisible = true
                binding.tvFallbackNote.setText(R.string.theme_unmatched_fallback_note)
                binding.tvTitle.text = state.theme.name
                iconAdapter.submitList(state.icons)
                binding.btnApply.isEnabled = true
                binding.btnApply.alpha = 1f
                applyingDialog.render(state.applyProgress)
            }
        }
    }

    private fun handleEvent(event: IconPackDetailEvent) {
        when (event) {
            is IconPackDetailEvent.ShowMessage -> toast(getString(event.messageRes))
            IconPackDetailEvent.AppliedAndFinish -> {
                setResult(RESULT_OK, Intent().putExtra(ThemeNavArgs.RESULT_APPLIED, true))
                finish()
            }
        }
    }

    private companion object {
        const val ICON_COLUMNS = 4
        const val DISABLED_ALPHA = 0.6f
    }
}
