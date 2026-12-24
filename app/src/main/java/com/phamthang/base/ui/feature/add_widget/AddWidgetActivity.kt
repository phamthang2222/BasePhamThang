package com.phamthang.base.ui.feature.add_widget

import android.content.Intent
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityAddWidgetBinding
import com.phamthang.base.extention.tap
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.presentation.home.homewidget.HomeWidgetViews
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AddWidgetActivity : BaseActivity<AddWidgetVM, ActivityAddWidgetBinding>() {

    private var lastSnapshot: WidgetSnapshot? = null

    private val detailLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            finish()
        }
    }

    override fun createViewModel(): Class<AddWidgetVM> = AddWidgetVM::class.java

    override fun getViewDataBinding(): ActivityAddWidgetBinding =
        ActivityAddWidgetBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.itemWeather.tap { openDetail(WidgetKind.WEATHER) }
        binding.itemCalendar.tap { openDetail(WidgetKind.CALENDAR) }
        binding.itemClock.tap { openDetail(WidgetKind.ANALOG_CLOCK) }
        binding.itemBattery.tap { openDetail(WidgetKind.BATTERY) }
        binding.itemPhoto.tap { openDetail(WidgetKind.PHOTO) }
        binding.itemDay.tap { openDetail(WidgetKind.CLOCK) }
        binding.itemAppSuggestions.tap { openDetail(WidgetKind.APP_SUGGESTIONS) }
    }

    override fun bindViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    if (lastSnapshot != state.snapshot) {
                        lastSnapshot = state.snapshot
                        renderPreviews(state.snapshot)
                    }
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

    private fun renderPreviews(snapshot: WidgetSnapshot) {
        bindPreview(binding.previewWeather, WidgetKind.WEATHER, WidgetSize.SMALL, snapshot)
        bindPreview(binding.previewCalendar, WidgetKind.CALENDAR, WidgetSize.SMALL, snapshot)
        bindPreview(binding.previewClock, WidgetKind.ANALOG_CLOCK, WidgetSize.SMALL, snapshot)
        bindPreview(binding.previewBattery, WidgetKind.BATTERY, WidgetSize.SMALL, snapshot)
        bindPreview(binding.previewPhoto, WidgetKind.PHOTO, WidgetSize.SMALL, snapshot)
        bindPreview(binding.previewDay, WidgetKind.CLOCK, WidgetSize.SMALL, snapshot)
        bindPreview(binding.previewAppSuggestions, WidgetKind.APP_SUGGESTIONS, WidgetSize.MEDIUM, snapshot)
    }

    private fun bindPreview(
        container: FrameLayout,
        kind: WidgetKind,
        size: WidgetSize,
        snapshot: WidgetSnapshot,
    ) {
        container.removeAllViews()
        val card = HomeWidgetViews.createPreviewCard(this, kind, size, snapshot)
        container.addView(
            card,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    private fun openDetail(kind: WidgetKind) {
        val intent = Intent(this, AddWidgetDetailActivity::class.java).apply {
            putExtra(AddWidgetDetailActivity.EXTRA_WIDGET_KIND, kind.id)
            putExtra(EXTRA_TARGET_PAGE, viewModel.targetPage)
        }
        detailLauncher.launch(intent)
    }

    companion object {
        const val EXTRA_TARGET_PAGE = "extra_target_page"
    }
}
