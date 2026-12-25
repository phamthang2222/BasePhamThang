package com.phamthang.base.ui.feature.page_transition

import android.view.View
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.common.extension.tap
import com.phamthang.base.common.extension.toast
import com.phamthang.base.databinding.ActivityPageTransitionBinding
import com.phamthang.base.databinding.IncludePageTransitionRowBinding
import com.phamthang.launcher.domain.model.home.PageTransition
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Screen for previewing and choosing the launcher Home page swipe transition. */
@AndroidEntryPoint
class PageTransitionActivity : BaseActivity<ActivityPageTransitionBinding>() {

    private val viewModel: PageTransitionVM by viewModels()

    private lateinit var optionRows: List<TransitionRow>

    override fun getViewBinding(): ActivityPageTransitionBinding =
        ActivityPageTransitionBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        setupPreview()
        setupRows()
    }

    override fun bindViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    when (state) {
                        PageTransitionUiState.Loading -> Unit
                        is PageTransitionUiState.Ready -> renderTransition(state.selected)
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.saveFailed.collect {
                    toast(getString(R.string.app_save_failed))
                }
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

    private fun setupPreview() {
        renderDots(activePageIndex = 0)
        binding.previewPhone.onActivePageChanged = { activeIndex ->
            renderDots(activeIndex)
        }
    }

    private fun setupRows() {
        optionRows = listOf(
            TransitionRow(
                transition = PageTransition.DEFAULT,
                rowBinding = binding.rowDefault,
                iconRes = R.drawable.ic_transition_default,
                labelRes = R.string.page_transition_default,
                showDivider = true
            ),
            TransitionRow(
                transition = PageTransition.FLIP,
                rowBinding = binding.rowFlip,
                iconRes = R.drawable.ic_transition_flip,
                labelRes = R.string.page_transition_flip,
                showDivider = true
            ),
            TransitionRow(
                transition = PageTransition.ZOOM_IN,
                rowBinding = binding.rowZoomIn,
                iconRes = R.drawable.ic_transition_zoom_in,
                labelRes = R.string.page_transition_zoom_in,
                showDivider = true
            ),
            TransitionRow(
                transition = PageTransition.FADE,
                rowBinding = binding.rowFade,
                iconRes = R.drawable.ic_transition_fade,
                labelRes = R.string.page_transition_fade,
                showDivider = false
            )
        )

        optionRows.forEach { item ->
            item.rowBinding.ivIcon.setImageResource(item.iconRes)
            item.rowBinding.tvLabel.setText(item.labelRes)
            item.rowBinding.viewDivider.isVisible = item.showDivider
            item.rowBinding.layoutRow.tap {
                viewModel.selectTransition(item.transition)
            }
        }
    }

    private fun renderTransition(selected: PageTransition) {
        binding.previewPhone.setTransition(selected)
        optionRows.forEach { item ->
            val radioRes = if (item.transition == selected) {
                R.drawable.ic_transition_radio_checked
            } else {
                R.drawable.ic_transition_radio_unchecked
            }
            item.rowBinding.ivRadio.setImageResource(radioRes)
        }
    }

    private fun renderDots(activePageIndex: Int) {
        updateDot(binding.dotPage1, isActive = activePageIndex == 0)
        updateDot(binding.dotPage2, isActive = activePageIndex == 1)
    }

    private fun updateDot(dot: View, isActive: Boolean) {
        val sizePx = dpToPx(if (isActive) ACTIVE_DOT_DP else INACTIVE_DOT_DP)
        val params = dot.layoutParams
        if (params.width != sizePx || params.height != sizePx) {
            params.width = sizePx
            params.height = sizePx
            dot.layoutParams = params
        }
        dot.setBackgroundResource(
            if (isActive) R.drawable.bg_transition_dot_active
            else R.drawable.bg_transition_dot_inactive
        )
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private data class TransitionRow(
        val transition: PageTransition,
        val rowBinding: IncludePageTransitionRowBinding,
        @DrawableRes val iconRes: Int,
        @StringRes val labelRes: Int,
        val showDivider: Boolean
    )

    private companion object {
        const val ACTIVE_DOT_DP = 8
        const val INACTIVE_DOT_DP = 6
    }
}
