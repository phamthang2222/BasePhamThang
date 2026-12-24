package com.phamthang.base.ui.feature.add_widget

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager2.widget.ViewPager2
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityAddWidgetDetailBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.presentation.home.homewidget.HomeWidgetViews
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@AndroidEntryPoint
class AddWidgetDetailActivity : BaseActivity<AddWidgetDetailVM, ActivityAddWidgetDetailBinding>() {

    private val pagerAdapter = WidgetVariantPagerAdapter()
    private var renderedKind: WidgetKind? = null
    private var renderedSizes: List<WidgetSize> = emptyList()
    private var renderedSnapshot: WidgetSnapshot? = null

    private val pageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            updateDots(position)
        }
    }

    override fun createViewModel(): Class<AddWidgetDetailVM> = AddWidgetDetailVM::class.java

    override fun getViewDataBinding(): ActivityAddWidgetDetailBinding =
        ActivityAddWidgetDetailBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.viewPagerVariants.adapter = pagerAdapter
        binding.viewPagerVariants.registerOnPageChangeCallback(pageChangeCallback)
        binding.btnAddWidget.tap {
            val selectedSize = pagerAdapter.getSizeAt(binding.viewPagerVariants.currentItem)
                ?: return@tap
            viewModel.addWidget(selectedSize)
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

    override fun onDestroy() {
        binding.viewPagerVariants.unregisterOnPageChangeCallback(pageChangeCallback)
        super.onDestroy()
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top, bottom = systemBars.bottom)
            insets
        }
    }

    private fun render(state: AddWidgetDetailUiState) {
        when (state) {
            AddWidgetDetailUiState.Error -> {
                finish()
            }

            is AddWidgetDetailUiState.Content -> {
                if (renderedKind != state.kind) {
                    renderedKind = state.kind
                    val nameRes = HomeWidgetViews.nameRes(state.kind)
                    binding.tvToolbarTitle.setText(nameRes)
                    binding.tvWidgetTitle.setText(nameRes)
                    binding.tvWidgetDescription.setText(HomeWidgetViews.descriptionRes(state.kind))
                }
                if (renderedSizes != state.sizes || renderedSnapshot != state.snapshot) {
                    val sizesChanged = renderedSizes != state.sizes
                    renderedSizes = state.sizes
                    renderedSnapshot = state.snapshot
                    pagerAdapter.submit(state.kind, state.sizes, state.snapshot)
                    if (sizesChanged) {
                        setupDots(state.sizes.size, binding.viewPagerVariants.currentItem)
                    }
                }
                binding.btnAddWidget.isEnabled = !state.isApplying
                binding.btnAddWidget.alpha = if (state.isApplying) DISABLED_ALPHA else 1f
            }
        }
    }

    private fun setupDots(count: Int, selectedIndex: Int) {
        binding.layoutDots.removeAllViews()
        val dotSize = dpToPx(this, DOT_SIZE_DP)
        val dotGap = dpToPx(this, DOT_GAP_DP)
        for (i in 0 until count) {
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dotSize, dotSize).apply {
                    if (i > 0) marginStart = dotGap
                }
                setBackgroundResource(
                    if (i == selectedIndex) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive,
                )
            }
            binding.layoutDots.addView(dot)
        }
    }

    private fun updateDots(selectedIndex: Int) {
        val count = binding.layoutDots.childCount
        for (i in 0 until count) {
            binding.layoutDots.getChildAt(i).setBackgroundResource(
                if (i == selectedIndex) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive,
            )
        }
    }

    private fun handleEvent(event: AddWidgetDetailEvent) {
        when (event) {
            is AddWidgetDetailEvent.ShowMessage -> toast(getString(event.messageRes))
            AddWidgetDetailEvent.AppliedAndFinish -> {
                setResult(RESULT_OK)
                finish()
            }
        }
    }

    private fun dpToPx(context: Context, dp: Int): Int =
        (dp * context.resources.displayMetrics.density).roundToInt()

    companion object {
        const val EXTRA_WIDGET_KIND = "extra_widget_kind"
        private const val DOT_SIZE_DP = 8
        private const val DOT_GAP_DP = 8
        private const val DISABLED_ALPHA = 0.6f
    }
}
