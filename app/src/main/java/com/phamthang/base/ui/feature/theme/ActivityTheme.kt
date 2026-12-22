package com.phamthang.base.ui.feature.theme

import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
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
import com.phamthang.base.databinding.ActivityThemeBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.base.ui.feature.theme.adapter.ThemeCategoryAdapter
import com.phamthang.base.ui.feature.theme.adapter.ThemeChipItem
import com.phamthang.base.ui.feature.theme.adapter.ThemeGridAdapter
import com.phamthang.base.ui.feature.theme.detail.IconPackDetailActivity
import com.phamthang.base.ui.feature.theme.detail.ThemeDetailActivity
import com.phamthang.base.ui.feature.theme.detail.WallpaperDetailActivity
import com.phamthang.base.ui.feature.theme.detail.WidgetDetailActivity
import com.phamthang.base.ui.feature.theme.dialog.ResetIconDialog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Main Theme Settings screen hosting Theme, Icons, Wallpaper, and Widgets tabs. */
@AndroidEntryPoint
class ActivityTheme : BaseActivity<ThemeMainVM, ActivityThemeBinding>() {

    private lateinit var categoryAdapter: ThemeCategoryAdapter
    private lateinit var gridAdapter: ThemeGridAdapter
    private val toastHelper by lazy { ThemeToastHelper(this) }

    private val detailLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val applied = result.data?.getBooleanExtra(ThemeNavArgs.RESULT_APPLIED, false) == true
        if (result.resultCode == RESULT_OK && applied) {
            toastHelper.showApplied()
        }
    }

    override fun createViewModel(): Class<ThemeMainVM> = ThemeMainVM::class.java

    override fun getViewDataBinding(): ActivityThemeBinding =
        ActivityThemeBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        setupTabs()
        setupLists()
        setupActions()
    }

    override fun bindViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state -> renderState(state) }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event -> handleEvent(event) }
            }
        }
    }

    override fun onDestroy() {
        toastHelper.dismiss()
        super.onDestroy()
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top, bottom = systemBars.bottom)
            insets
        }
    }

    private fun setupTabs() {
        binding.tabTheme.tap { viewModel.selectTab(ThemeTab.THEME) }
        binding.tabIcons.tap { viewModel.selectTab(ThemeTab.ICONS) }
        binding.tabWallpaper.tap { viewModel.selectTab(ThemeTab.WALLPAPER) }
        binding.tabWidgets.tap { viewModel.selectTab(ThemeTab.WIDGETS) }
    }

    private fun setupLists() {
        categoryAdapter = ThemeCategoryAdapter { category ->
            viewModel.selectCategory(category)
        }
        binding.rvCategories.adapter = categoryAdapter

        gridAdapter = ThemeGridAdapter { entry ->
            openDetail(entry)
        }
        val gridLayoutManager = GridLayoutManager(this, GRID_SPAN_COUNT).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int = gridAdapter.getSpanSize(position)
            }
        }
        binding.rvItems.layoutManager = gridLayoutManager
        binding.rvItems.adapter = gridAdapter
        binding.rvItems.itemAnimator = null
    }

    private fun setupActions() {
        binding.tvResetDefaultIcon.tap {
            ResetIconDialog(this) {
                viewModel.resetIcons()
            }.show()
        }
        binding.btnTryAgain.tap {
            viewModel.retryCurrentTab()
        }
    }

    private fun renderState(state: ThemeMainUiState) {
        binding.tvResetDefaultIcon.isVisible = state.showResetIconAction
        binding.tvResetDefaultIcon.isEnabled = !state.isResettingIcons

        renderTabSelection(state.selectedTab)

        val chipItems = state.categories.map { category ->
            ThemeChipItem(category = category, isSelected = category == state.selectedCategory)
        }
        categoryAdapter.submitList(chipItems)

        when (val content = state.contentState) {
            ThemeContentState.Loading -> {
                binding.progressLoading.isVisible = true
                binding.rvItems.isVisible = false
                binding.layoutEmpty.isVisible = false
                binding.layoutError.isVisible = false
            }

            is ThemeContentState.Content -> {
                binding.progressLoading.isVisible = false
                binding.rvItems.isVisible = true
                binding.layoutEmpty.isVisible = false
                binding.layoutError.isVisible = false
                gridAdapter.submitList(content.items)
            }

            ThemeContentState.Empty -> {
                binding.progressLoading.isVisible = false
                binding.rvItems.isVisible = false
                binding.layoutEmpty.isVisible = true
                binding.layoutError.isVisible = false
                binding.tvEmptyTitle.setText(emptyTitleRes(state.selectedTab))
                gridAdapter.submitList(emptyList())
            }

            ThemeContentState.Error -> {
                binding.progressLoading.isVisible = false
                binding.rvItems.isVisible = false
                binding.layoutEmpty.isVisible = false
                binding.layoutError.isVisible = true
                binding.tvErrorTitle.setText(errorTitleRes(state.selectedTab))
                gridAdapter.submitList(emptyList())
            }
        }
    }

    private fun renderTabSelection(selectedTab: ThemeTab) {
        updateTabAppearance(binding.tvTabTheme, binding.indicatorTheme, selectedTab == ThemeTab.THEME)
        updateTabAppearance(binding.tvTabIcons, binding.indicatorIcons, selectedTab == ThemeTab.ICONS)
        updateTabAppearance(binding.tvTabWallpaper, binding.indicatorWallpaper, selectedTab == ThemeTab.WALLPAPER)
        updateTabAppearance(binding.tvTabWidgets, binding.indicatorWidgets, selectedTab == ThemeTab.WIDGETS)
    }

    private fun updateTabAppearance(textView: TextView, indicator: View, isSelected: Boolean) {
        if (isSelected) {
            textView.setTextColor(ContextCompat.getColor(this, R.color.theme_primary))
            textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            textView.typeface = ResourcesCompat.getFont(this, R.font.inter_24pt_semibold)
            indicator.visibility = View.VISIBLE
        } else {
            textView.setTextColor(ContextCompat.getColor(this, R.color.theme_text_muted))
            textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            textView.typeface = ResourcesCompat.getFont(this, R.font.inter_24pt_medium)
            indicator.visibility = View.INVISIBLE
        }
    }

    private fun handleEvent(event: ThemeMainEvent) {
        when (event) {
            ThemeMainEvent.IconsResetSuccess -> toastHelper.showApplied()
            ThemeMainEvent.ActionFailed -> toast(getString(R.string.theme_apply_failed))
        }
    }

    private fun openDetail(entry: ThemeGridEntry) {
        val (targetClass, itemId) = when (entry) {
            is ThemeGridEntry.Theme -> ThemeDetailActivity::class.java to entry.item.id
            is ThemeGridEntry.IconPack -> IconPackDetailActivity::class.java to entry.item.id
            is ThemeGridEntry.Wallpaper -> WallpaperDetailActivity::class.java to entry.item.id
            is ThemeGridEntry.Widget -> WidgetDetailActivity::class.java to entry.item.id
        }
        val intent = Intent(this, targetClass).apply {
            putExtra(ThemeNavArgs.EXTRA_ITEM_ID, itemId)
        }
        detailLauncher.launch(intent)
    }

    private fun emptyTitleRes(tab: ThemeTab): Int = when (tab) {
        ThemeTab.THEME -> R.string.theme_empty_themes_title
        ThemeTab.ICONS -> R.string.theme_empty_icons_title
        ThemeTab.WALLPAPER -> R.string.theme_empty_wallpapers_title
        ThemeTab.WIDGETS -> R.string.theme_empty_widgets_title
    }

    private fun errorTitleRes(tab: ThemeTab): Int = when (tab) {
        ThemeTab.THEME -> R.string.theme_error_themes_title
        ThemeTab.ICONS -> R.string.theme_error_icons_title
        ThemeTab.WALLPAPER -> R.string.theme_error_wallpapers_title
        ThemeTab.WIDGETS -> R.string.theme_error_widgets_title
    }

    companion object {
        private const val GRID_SPAN_COUNT = 2
    }
}
