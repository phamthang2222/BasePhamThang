package com.phamthang.base.ui.feature.change_app_icon

import android.content.Context
import android.content.Intent
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.GridLayoutManager
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.common.extension.collectLifecycleFlow
import com.phamthang.base.common.extension.tap
import com.phamthang.base.common.extension.toast
import com.phamthang.base.databinding.ActivityChooseAppIconBinding
import com.phamthang.base.ui.feature.theme.dialog.ThemeApplyingDialog
import com.phamthang.base.ui.feature.theme.loadThemeImage
import dagger.hilt.android.AndroidEntryPoint

/** Bước 2 của luồng đổi icon: xem icon hiện tại, chọn icon mới từ mọi theme rồi áp dụng. */
@AndroidEntryPoint
class ChooseAppIconActivity : BaseActivity<ActivityChooseAppIconBinding>() {

    private val viewModel: ChooseAppIconVM by viewModels()

    private val optionAdapter by lazy { IconOptionAdapter { viewModel.select(it) } }
    private val applyingDialog by lazy { ThemeApplyingDialog(this) { viewModel.cancelApply() } }

    /** Icon mới đang hiện ở phần xem trước, để không tải lại ảnh khi state đổi vì lý do khác. */
    private var previewed: IconOption? = null

    override fun getViewBinding(): ActivityChooseAppIconBinding =
        ActivityChooseAppIconBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvIcons.apply {
            layoutManager = GridLayoutManager(this@ChooseAppIconActivity, ICON_COLUMNS)
            adapter = optionAdapter
            itemAnimator = null
            setHasFixedSize(true)
        }
        binding.tvRetry.tap { viewModel.retry() }
        binding.btnApply.tap { viewModel.apply() }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState, action = ::render)
        collectLifecycleFlow(viewModel.events, action = ::handleEvent)
    }

    private fun render(state: ChooseAppIconUiState) {
        binding.tvAppName.text = state.appLabel
        binding.ivCurrentIcon.setImageBitmap(state.currentIcon)
        renderNewIcon(state.selected)
        optionAdapter.submitList(state.options.map { IconOptionRow(it, isSelected = it == state.selected) })
        binding.progressBar.isVisible = state.isLoading
        binding.tvRetry.isVisible = state.isCatalogMissing && !state.isLoading
        updateApplyButton(enabled = state.selected != null)
        applyingDialog.render(state.applyProgress)
    }

    /** Chưa chọn thì chỉ hiện icon hiện tại ở giữa; chọn rồi thì hiện mũi tên và icon mới bên cạnh. */
    private fun renderNewIcon(option: IconOption?) {
        binding.ivArrow.isVisible = option != null
        binding.layoutNewIcon.isVisible = option != null
        if (option == previewed) return
        previewed = option
        when (option) {
            null -> binding.ivNewIcon.loadThemeImage(url = null, version = 0)
            is IconOption.Themed -> binding.ivNewIcon.loadThemeImage(option.choice.url, option.choice.version)
            is IconOption.Default -> {
                Glide.with(binding.ivNewIcon).clear(binding.ivNewIcon)
                binding.ivNewIcon.setImageBitmap(option.icon)
            }
        }
    }

    private fun updateApplyButton(enabled: Boolean) {
        if (binding.btnApply.isEnabled == enabled) return
        binding.btnApply.isEnabled = enabled
        binding.btnApply.setBackgroundResource(
            if (enabled) R.drawable.bg_theme_primary_btn else R.drawable.bg_app_name_save_disabled
        )
        binding.btnApply.setTextColor(
            ContextCompat.getColor(this, if (enabled) R.color.white else R.color.theme_text_secondary)
        )
        binding.btnApply.typeface = ResourcesCompat.getFont(
            this, if (enabled) R.font.inter_24pt_semibold else R.font.inter_24pt_medium
        )
    }

    private fun handleEvent(event: ChooseAppIconEvent) {
        when (event) {
            is ChooseAppIconEvent.ShowMessage -> toast(getString(event.messageRes))
            ChooseAppIconEvent.AppNotFound -> finish()
            ChooseAppIconEvent.Applied -> {
                setResult(RESULT_OK)
                finish()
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

    companion object {
        const val EXTRA_APP_KEY = "extra_app_key"
        private const val ICON_COLUMNS = 4

        fun createIntent(context: Context, appKey: String): Intent =
            Intent(context, ChooseAppIconActivity::class.java).putExtra(EXTRA_APP_KEY, appKey)
    }
}
