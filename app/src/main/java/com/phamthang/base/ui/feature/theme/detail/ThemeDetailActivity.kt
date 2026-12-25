package com.phamthang.base.ui.feature.theme.detail

import android.content.Intent
import android.widget.TextView
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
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
import com.phamthang.base.common.extension.tap
import com.phamthang.base.common.extension.toast
import com.phamthang.base.databinding.ActivityThemeDetailBinding
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.detail.adapter.IconPreviewAdapter
import com.phamthang.base.ui.feature.theme.detail.adapter.WidgetPreviewAdapter
import com.phamthang.base.ui.feature.theme.dialog.ThemeApplyingDialog
import com.phamthang.base.ui.feature.theme.loadThemeImage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Theme detail preview & 3-step apply wizard:
 * Overview -> Icons -> Widget (each card has its own Apply) -> Wallpaper (direct Home + Lock).
 * Steps the theme has no data for are skipped.
 */
@AndroidEntryPoint
class ThemeDetailActivity : BaseActivity<ActivityThemeDetailBinding>() {

    private val viewModel: ThemeDetailVM by viewModels()

    private val iconAdapter = IconPreviewAdapter()
    private val widgetAdapter = WidgetPreviewAdapter { viewModel.applyWidgets(it.kinds) }
    private val applyingDialog by lazy { ThemeApplyingDialog(this) { viewModel.cancelApply() } }
    private var loadedOverviewUrl: String? = null
    private var loadedWallpaperUrl: String? = null
    private var hasReportedApplied = false

    override fun getViewBinding(): ActivityThemeDetailBinding =
        ActivityThemeDetailBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvIcons.apply {
            layoutManager = GridLayoutManager(this@ThemeDetailActivity, ICON_COLUMNS)
            adapter = iconAdapter
            setHasFixedSize(true)
        }
        binding.rvWidgets.apply {
            layoutManager = widgetAdapter.createLayoutManager(this@ThemeDetailActivity)
            adapter = widgetAdapter
        }
        binding.tvSkip.tap { viewModel.onSkip() }
        binding.stepIcons.tap { viewModel.selectStep(ThemeWizardStep.ICONS) }
        binding.stepWidget.tap { viewModel.selectStep(ThemeWizardStep.WIDGET) }
        binding.stepWallpaper.tap { viewModel.selectStep(ThemeWizardStep.WALLPAPER) }
        binding.btnPrimaryAction.tap {
            val width = binding.rootLayout.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
            val height = binding.rootLayout.height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
            viewModel.onPrimaryAction(width, height)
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

    override fun onBackPressCustom() {
        if (!viewModel.handleBack()) {
            super.onBackPressCustom()
        }
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top, bottom = systemBars.bottom)
            insets
        }
    }

    private fun render(state: ThemeDetailUiState) {
        when (state) {
            ThemeDetailUiState.Loading -> {
                binding.progressBar.isVisible = true
                binding.tvError.isVisible = false
                binding.layoutStepIndicator.isVisible = false
//                binding.tvSkip.isVisible = false
                binding.layoutOverviewStage.isVisible = false
                binding.layoutIconsStage.isVisible = false
                binding.rvWidgets.isVisible = false
                binding.layoutWallpaperStage.isVisible = false
                binding.btnPrimaryAction.isEnabled = false
                binding.btnPrimaryAction.alpha = DISABLED_ALPHA
            }

            ThemeDetailUiState.Error -> {
                binding.progressBar.isVisible = false
                binding.tvError.isVisible = true
                binding.layoutStepIndicator.isVisible = false
//                binding.tvSkip.isVisible = false
                binding.layoutOverviewStage.isVisible = false
                binding.layoutIconsStage.isVisible = false
                binding.rvWidgets.isVisible = false
                binding.layoutWallpaperStage.isVisible = false
                binding.btnPrimaryAction.isEnabled = false
                binding.btnPrimaryAction.alpha = DISABLED_ALPHA
            }

            is ThemeDetailUiState.Content -> renderContent(state)
        }
    }

    private fun renderContent(state: ThemeDetailUiState.Content) {
        if (state.hasAnyApplied && !hasReportedApplied) {
            hasReportedApplied = true
            setResult(RESULT_OK, Intent().putExtra(ThemeNavArgs.RESULT_APPLIED, true))
        }

        applyingDialog.render(state.applyProgress)
        binding.progressBar.isVisible = false
        binding.tvError.isVisible = false
        binding.tvTitle.text = state.theme.name

        val isWizard = state.step != ThemeWizardStep.OVERVIEW
        binding.layoutStepIndicator.isVisible = isWizard
//        binding.tvSkip.isVisible = isWizard

        binding.layoutOverviewStage.isVisible = state.step == ThemeWizardStep.OVERVIEW
        binding.layoutIconsStage.isVisible = state.step == ThemeWizardStep.ICONS
        binding.rvWidgets.isVisible = state.step == ThemeWizardStep.WIDGET
        binding.layoutWallpaperStage.isVisible = state.step == ThemeWizardStep.WALLPAPER

        if (isWizard) {
            renderStepIndicator(state)
        }

        if (loadedOverviewUrl != state.theme.thumbnail) {
            loadedOverviewUrl = state.theme.thumbnail
            binding.ivOverviewPreview.loadThemeImage(state.theme.thumbnail, state.theme.version)
        }

        iconAdapter.submitList(state.icons)

        widgetAdapter.submitList(state.widgets)

        val wallpaper = state.theme.wallpaper
        if (wallpaper != null && loadedWallpaperUrl != wallpaper.url) {
            loadedWallpaperUrl = wallpaper.url
            binding.ivWallpaperPreview.loadThemeImage(
                url = wallpaper.url,
                version = state.theme.version,
                thumbnailUrl = wallpaper.thumbnail,
            )
        }

        val buttonTextRes = when (state.step) {
            ThemeWizardStep.OVERVIEW -> R.string.theme_continue
            ThemeWizardStep.ICONS -> R.string.theme_apply_icons
            ThemeWizardStep.WIDGET -> R.string.theme_continue
            ThemeWizardStep.WALLPAPER -> R.string.theme_apply_wallpaper
        }
        binding.btnPrimaryAction.setText(buttonTextRes)
        // Bước Widget theo Figma: mỗi ô có nút Apply riêng nên không có nút chung ở dưới.
        binding.btnPrimaryAction.isVisible = state.step != ThemeWizardStep.WIDGET
        binding.btnPrimaryAction.isEnabled = true
        binding.btnPrimaryAction.alpha = 1f
    }

    /** Chỉ hiện các bước mà theme có và tô đậm bước đang mở. */
    private fun renderStepIndicator(state: ThemeDetailUiState.Content) {
        val activeStep = state.step
        binding.stepIcons.isVisible = ThemeWizardStep.ICONS in state.steps
        binding.stepWidget.isVisible = ThemeWizardStep.WIDGET in state.steps
        binding.stepWallpaper.isVisible = ThemeWizardStep.WALLPAPER in state.steps
        updateStepPill(binding.stepIcons, activeStep == ThemeWizardStep.ICONS)
        updateStepPill(binding.stepWidget, activeStep == ThemeWizardStep.WIDGET)
        updateStepPill(binding.stepWallpaper, activeStep == ThemeWizardStep.WALLPAPER)
    }

    private fun updateStepPill(view: TextView, isActive: Boolean) {
        if (isActive) {
            view.setBackgroundResource(R.drawable.bg_theme_step_active)
            view.setTextColor(ContextCompat.getColor(this, R.color.white))
            view.typeface = ResourcesCompat.getFont(this, R.font.inter_24pt_semibold)
        } else {
            view.background = null
            view.setTextColor(ContextCompat.getColor(this, R.color.theme_text_muted))
            view.typeface = ResourcesCompat.getFont(this, R.font.inter_24pt_medium)
        }
    }

    private fun handleEvent(event: ThemeDetailEvent) {
        when (event) {
            is ThemeDetailEvent.ShowMessage -> toast(getString(event.messageRes))
            is ThemeDetailEvent.FinishWithResult -> {
                if (event.applied) {
                    setResult(RESULT_OK, Intent().putExtra(ThemeNavArgs.RESULT_APPLIED, true))
                }
                finish()
            }
        }
    }

    private companion object {
        const val ICON_COLUMNS = 4
        const val DISABLED_ALPHA = 0.6f
    }
}
