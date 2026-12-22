package com.phamthang.base.ui.feature.theme.detail

import android.content.Intent
import android.net.Uri
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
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
import com.bumptech.glide.Glide
import com.google.android.material.card.MaterialCardView
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityThemeDetailBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.base.ui.feature.theme.ThemeNavArgs
import com.phamthang.base.ui.feature.theme.detail.adapter.IconPreviewAdapter
import com.phamthang.launcher.model.WidgetSize
import com.phamthang.launcher.theme.WidgetCatalogItem
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Theme detail preview & 3-step apply wizard:
 * Overview -> Icons (24 icons) -> Widget (individual apply cards) -> Wallpaper (direct Home + Lock).
 */
@AndroidEntryPoint
class ThemeDetailActivity : BaseActivity<ThemeDetailVM, ActivityThemeDetailBinding>() {

    private val iconAdapter = IconPreviewAdapter()
    private val widgetButtons = mutableMapOf<String, TextView>()
    private var renderedWidgetIds: List<String> = emptyList()
    private var loadedOverviewAsset: String? = null
    private var loadedWallpaperAsset: String? = null
    private var hasReportedApplied = false

    override fun createViewModel(): Class<ThemeDetailVM> = ThemeDetailVM::class.java

    override fun getViewDataBinding(): ActivityThemeDetailBinding =
        ActivityThemeDetailBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvIcons.apply {
            layoutManager = GridLayoutManager(this@ThemeDetailActivity, ICON_COLUMNS)
            adapter = iconAdapter
            setHasFixedSize(true)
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
                binding.tvSkip.isVisible = false
                binding.layoutOverviewStage.isVisible = false
                binding.layoutIconsStage.isVisible = false
                binding.scrollWidgets.isVisible = false
                binding.layoutWallpaperStage.isVisible = false
                binding.btnPrimaryAction.isEnabled = false
                binding.btnPrimaryAction.alpha = DISABLED_ALPHA
            }

            ThemeDetailUiState.Error -> {
                binding.progressBar.isVisible = false
                binding.tvError.isVisible = true
                binding.layoutStepIndicator.isVisible = false
                binding.tvSkip.isVisible = false
                binding.layoutOverviewStage.isVisible = false
                binding.layoutIconsStage.isVisible = false
                binding.scrollWidgets.isVisible = false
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

        val isBusy = state.applyingAction != ThemeApplyAction.NONE
        binding.progressBar.isVisible = isBusy
        binding.tvError.isVisible = false
        binding.tvTitle.text = state.theme.name

        val isWizard = state.step != ThemeWizardStep.OVERVIEW
        binding.layoutStepIndicator.isVisible = isWizard
        binding.tvSkip.isVisible = isWizard

        binding.layoutOverviewStage.isVisible = state.step == ThemeWizardStep.OVERVIEW
        binding.layoutIconsStage.isVisible = state.step == ThemeWizardStep.ICONS
        binding.scrollWidgets.isVisible = state.step == ThemeWizardStep.WIDGET
        binding.layoutWallpaperStage.isVisible = state.step == ThemeWizardStep.WALLPAPER

        if (isWizard) {
            renderStepIndicator(state.step)
        }

        if (loadedOverviewAsset != state.theme.previewAssetPath) {
            loadedOverviewAsset = state.theme.previewAssetPath
            Glide.with(binding.ivOverviewPreview)
                .load(Uri.parse("file:///android_asset/${state.theme.previewAssetPath}"))
                .into(binding.ivOverviewPreview)
        }

        iconAdapter.submitList(state.icons)

        val currentWidgetIds = state.widgets.map { it.id }
        if (renderedWidgetIds != currentWidgetIds) {
            renderedWidgetIds = currentWidgetIds
            buildWidgetCards(state.widgets)
        }
        updateWidgetButtons(state.appliedWidgetIds, state.applyingWidgetIds)

        val wpPath = state.wallpaper?.assetPath
        if (wpPath != null && loadedWallpaperAsset != wpPath) {
            loadedWallpaperAsset = wpPath
            Glide.with(binding.ivWallpaperPreview)
                .load(Uri.parse("file:///android_asset/$wpPath"))
                .into(binding.ivWallpaperPreview)
        }

        val buttonTextRes = when (state.step) {
            ThemeWizardStep.OVERVIEW -> R.string.theme_continue
            ThemeWizardStep.ICONS -> R.string.theme_apply_icons
            ThemeWizardStep.WIDGET -> R.string.theme_continue
            ThemeWizardStep.WALLPAPER -> R.string.theme_apply_wallpaper
        }
        binding.btnPrimaryAction.setText(buttonTextRes)
        binding.btnPrimaryAction.isEnabled = !isBusy
        binding.btnPrimaryAction.alpha = if (isBusy) DISABLED_ALPHA else 1f
    }

    private fun renderStepIndicator(activeStep: ThemeWizardStep) {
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

    private fun buildWidgetCards(widgets: List<WidgetCatalogItem>) {
        binding.layoutWidgetsContainer.removeAllViews()
        widgetButtons.clear()

        widgets.forEachIndexed { index, widget ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_theme_card_surface)
                elevation = dpToPx(3).toFloat()
                val pad = dpToPx(16)
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    if (index > 0) topMargin = dpToPx(14)
                }
            }

            val previewFrame = MaterialCardView(this).apply {
                radius = dpToPx(16).toFloat()
                cardElevation = 0f
                strokeWidth = 0
                setCardBackgroundColor(ContextCompat.getColor(context, R.color.theme_soft_blue))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dpToPx(widgetPreviewHeightDp(widget.size)),
                )
            }

            val previewImage = ImageView(this).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = null
                val pad = dpToPx(12)
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                )
            }
            Glide.with(previewImage)
                .load(Uri.parse("file:///android_asset/${widget.previewAssetPath}"))
                .into(previewImage)
            previewFrame.addView(previewImage)
            card.addView(previewFrame)

            val footerRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    topMargin = dpToPx(12)
                }
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f,
                ).apply {
                    marginEnd = dpToPx(12)
                }
            }

            val titleView = TextView(this).apply {
                text = widget.name
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTextColor(ContextCompat.getColor(context, R.color.theme_text_primary))
                typeface = ResourcesCompat.getFont(context, R.font.inter_24pt_semibold)
                includeFontPadding = false
            }

            val sizeView = TextView(this).apply {
                setText(sizeLabelRes(widget.size))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(ContextCompat.getColor(context, R.color.theme_text_secondary))
                typeface = ResourcesCompat.getFont(context, R.font.inter_24pt_medium)
                includeFontPadding = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    topMargin = dpToPx(4)
                }
            }
            infoCol.addView(titleView)
            infoCol.addView(sizeView)

            val applyButton = TextView(this).apply {
                setText(R.string.theme_apply)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(ContextCompat.getColor(context, R.color.white))
                typeface = ResourcesCompat.getFont(context, R.font.inter_24pt_semibold)
                gravity = Gravity.CENTER
                includeFontPadding = false
                setBackgroundResource(R.drawable.bg_theme_primary_btn)
                setPadding(dpToPx(20), 0, dpToPx(20), 0)
                minWidth = dpToPx(88)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dpToPx(40),
                )
                tap { viewModel.applyWidget(widget) }
            }

            footerRow.addView(infoCol)
            footerRow.addView(applyButton)
            card.addView(footerRow)

            binding.layoutWidgetsContainer.addView(card)
            widgetButtons[widget.id] = applyButton
        }
    }

    private fun updateWidgetButtons(
        appliedIds: Set<String>,
        applyingIds: Set<String>,
    ) {
        widgetButtons.forEach { (id, button) ->
            when {
                id in appliedIds -> {
                    button.setText(R.string.theme_applied)
                    button.setBackgroundResource(R.drawable.bg_theme_secondary_btn)
                    button.setTextColor(ContextCompat.getColor(this, R.color.theme_text_secondary))
                    button.isEnabled = false
                    button.alpha = 1f
                }

                id in applyingIds -> {
                    button.setText(R.string.theme_apply)
                    button.setBackgroundResource(R.drawable.bg_theme_primary_btn)
                    button.setTextColor(ContextCompat.getColor(this, R.color.white))
                    button.isEnabled = false
                    button.alpha = DISABLED_ALPHA
                }

                else -> {
                    button.setText(R.string.theme_apply)
                    button.setBackgroundResource(R.drawable.bg_theme_primary_btn)
                    button.setTextColor(ContextCompat.getColor(this, R.color.white))
                    button.isEnabled = true
                    button.alpha = 1f
                }
            }
        }
    }

    private fun sizeLabelRes(size: WidgetSize): Int = when (size) {
        WidgetSize.SMALL -> R.string.theme_widget_size_small
        WidgetSize.MEDIUM -> R.string.theme_widget_size_medium
        WidgetSize.LARGE -> R.string.theme_widget_size_large
    }

    private fun widgetPreviewHeightDp(size: WidgetSize): Int = when (size) {
        WidgetSize.SMALL -> 150
        WidgetSize.MEDIUM -> 140
        WidgetSize.LARGE -> 220
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()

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
