package com.phamthang.base.ui.feature.home_layout

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Space
import androidx.activity.viewModels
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
import com.phamthang.base.databinding.ActivityHomeLayoutBinding
import com.phamthang.base.databinding.IncludeHomeLayoutGridItemBinding
import com.phamthang.base.databinding.IncludeHomeLayoutToggleRowBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Màn Home layout: chọn lưới, ẩn thanh điều hướng, tự dồn icon, ẩn tên app và cỡ chữ cho màn Home của launcher. */
@AndroidEntryPoint
class HomeLayoutActivity : BaseActivity<ActivityHomeLayoutBinding>() {

    private val viewModel: HomeLayoutVM by viewModels()

    override fun getViewBinding(): ActivityHomeLayoutBinding =
        ActivityHomeLayoutBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        setupGridCards()
        setupToggleRows()
        setupTextSizeSeekBar()
    }

    override fun bindViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Chưa đọc xong tuỳ chọn đã lưu thì chưa vẽ, để không nháy giá trị mặc định.
                viewModel.uiState.collect { state ->
                    when (state) {
                        HomeLayoutUiState.Loading -> Unit
                        is HomeLayoutUiState.Ready -> renderState(state)
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.saveFailed.collect { toast(getString(R.string.app_save_failed)) }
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

    private fun setupGridCards() {
        setupGridItem(binding.grid4x5, HomeGridOption.GRID_4_5, R.string.home_layout_grid_4_5)
        setupGridItem(binding.grid4x6, HomeGridOption.GRID_4_6, R.string.home_layout_grid_4_6)
        setupGridItem(binding.grid4x7, HomeGridOption.GRID_4_7, R.string.home_layout_grid_4_7)
    }

    private fun setupGridItem(
        itemBinding: IncludeHomeLayoutGridItemBinding,
        option: HomeGridOption,
        @StringRes labelRes: Int
    ) {
        itemBinding.tvGridLabel.setText(labelRes)
        populateMiniGrid(itemBinding.layoutPreviewApps, option.rows, option.columns)
        itemBinding.root.tap {
            viewModel.selectGrid(option)
        }
    }

    private fun populateMiniGrid(container: LinearLayout, rows: Int, columns: Int) {
        container.removeAllViews()
        val squareSizePx = dpToPx(10)
        for (r in 0 until rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }
            for (c in 0 until columns) {
                val appIcon = View(this).apply {
                    setBackgroundResource(R.drawable.bg_home_layout_preview_app)
                    layoutParams = LinearLayout.LayoutParams(squareSizePx, squareSizePx)
                }
                rowLayout.addView(appIcon)
                if (c < columns - 1) {
                    rowLayout.addView(
                        Space(this).apply {
                            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                        }
                    )
                }
            }
            container.addView(rowLayout)
        }
    }

    private fun setupToggleRows() {
        setupToggleRow(
            binding.rowHideNavigation,
            R.string.home_layout_hide_navigation,
            R.string.home_layout_hide_navigation_desc
        ) { viewModel.toggleHideNavigation() }

        setupToggleRow(
            binding.rowAutoArrange,
            R.string.home_layout_auto_arrange,
            R.string.home_layout_auto_arrange_desc
        ) { viewModel.toggleAutoArrange() }

        setupToggleRow(
            binding.rowHideAppName,
            R.string.home_layout_hide_app_name,
            R.string.home_layout_hide_app_name_desc
        ) { viewModel.toggleHideAppName() }

        setupToggleRow(
            binding.rowFlexibleTextSize,
            R.string.home_layout_flexible_text_size,
            R.string.home_layout_flexible_text_size_desc
        ) { viewModel.toggleFlexibleTextSize() }
    }

    private fun setupToggleRow(
        rowBinding: IncludeHomeLayoutToggleRowBinding,
        @StringRes titleRes: Int,
        @StringRes subtitleRes: Int,
        onToggle: () -> Unit
    ) {
        rowBinding.tvRowTitle.setText(titleRes)
        rowBinding.tvRowSubtitle.setText(subtitleRes)
        rowBinding.root.tap { onToggle() }
        rowBinding.ivSwitch.tap { onToggle() }
    }

    private fun setupTextSizeSeekBar() {
        binding.seekBarTextSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val percent = HomeLayoutVM.MIN_TEXT_SIZE_PERCENT + progress * HomeLayoutVM.TEXT_SIZE_STEP
                    viewModel.setTextSizePercent(percent)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
    }

    private fun renderState(state: HomeLayoutUiState.Ready) {
        renderGridSelection(binding.grid4x5, state.selectedGrid == HomeGridOption.GRID_4_5)
        renderGridSelection(binding.grid4x6, state.selectedGrid == HomeGridOption.GRID_4_6)
        renderGridSelection(binding.grid4x7, state.selectedGrid == HomeGridOption.GRID_4_7)

        renderSwitch(binding.rowHideNavigation, state.hideNavigation)
        renderSwitch(binding.rowAutoArrange, state.autoArrange)
        renderSwitch(binding.rowHideAppName, state.hideAppName)
        renderSwitch(binding.rowFlexibleTextSize, state.flexibleTextSize)

        binding.layoutTextSize.isVisible = !state.flexibleTextSize
        binding.tvTextSizePercent.text = getString(
            R.string.home_layout_text_size_percent,
            state.textSizePercent
        )
        val expectedProgress = (state.textSizePercent - HomeLayoutVM.MIN_TEXT_SIZE_PERCENT) /
            HomeLayoutVM.TEXT_SIZE_STEP
        if (binding.seekBarTextSize.progress != expectedProgress) {
            binding.seekBarTextSize.progress = expectedProgress
        }
    }

    private fun renderGridSelection(
        itemBinding: IncludeHomeLayoutGridItemBinding,
        isSelected: Boolean
    ) {
        itemBinding.root.setBackgroundResource(
            if (isSelected) R.drawable.bg_home_layout_grid_selected
            else R.drawable.bg_home_layout_grid_unselected
        )
        itemBinding.ivGridCheck.setImageResource(
            if (isSelected) R.drawable.ic_home_layout_checked
            else R.drawable.ic_home_layout_unchecked
        )
    }

    private fun renderSwitch(rowBinding: IncludeHomeLayoutToggleRowBinding, isChecked: Boolean) {
        rowBinding.ivSwitch.setImageResource(
            if (isChecked) R.drawable.ic_home_layout_switch_on
            else R.drawable.ic_home_layout_switch_off
        )
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
