package com.phamthang.base.ui.feature.change_app_icon

import android.widget.ImageView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityChangeAppIconBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.base.ui.feature.theme.ThemeToastHelper
import com.phamthang.base.ui.feature.theme.dialog.ResetIconDialog
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.utils.IconProvider
import com.phamthang.launcher.R as LauncherR
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Bước 1 của luồng đổi icon: chọn app cần đổi, hoặc trả mọi app về icon gốc. */
@AndroidEntryPoint
class ChangeAppIconActivity : BaseActivity<ChangeAppIconVM, ActivityChangeAppIconBinding>() {

    private val adapter = ChangeAppIconAdapter(bindIcon = ::bindIcon, onAppClick = ::openChooser)
    private val toastHelper by lazy { ThemeToastHelper(this) }

    /** Kiểu icon đang hiện trong danh sách. */
    private var shownIconStyle: IconProvider.IconStyle? = null

    private val chooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) toastHelper.showApplied()
        }

    override fun createViewModel(): Class<ChangeAppIconVM> = ChangeAppIconVM::class.java

    override fun getViewDataBinding(): ActivityChangeAppIconBinding =
        ActivityChangeAppIconBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvApps.adapter = adapter
        binding.btnReset.tap {
            if (binding.btnReset.isEnabled) ResetIconDialog(this) { viewModel.resetAll() }.show()
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState, action = ::render)
        collectLifecycleFlow(viewModel.resetFailed) {
            toast(getString(LauncherR.string.launcher_save_failed))
        }
    }

    override fun onDestroy() {
        toastHelper.dismiss()
        super.onDestroy()
    }

    private fun render(state: ChangeAppIconUiState) {
        val ready = state as? ChangeAppIconUiState.Ready
        val apps = ready?.apps.orEmpty()
        binding.cardApps.isVisible = apps.isNotEmpty()
        binding.tvEmpty.isVisible = ready != null && apps.isEmpty()
        updateResetButton(enabled = ready?.canReset == true)
        if (ready == null) return
        adapter.submitApps(apps)
        if (shownIconStyle != null && shownIconStyle != ready.iconStyle) {
            adapter.notifyItemRangeChanged(0, adapter.itemCount)
        }
        shownIconStyle = ready.iconStyle
    }

    private fun updateResetButton(enabled: Boolean) {
        binding.btnReset.isEnabled = enabled
        binding.btnReset.setTextColor(
            ContextCompat.getColor(this, if (enabled) R.color.theme_primary else R.color.theme_text_muted)
        )
    }

    private fun openChooser(app: LauncherApp) {
        chooserLauncher.launch(ChooseAppIconActivity.createIntent(this, app.key))
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top, bottom = systemBars.bottom)
            insets
        }
    }

    private fun bindIcon(imageView: ImageView, app: LauncherApp) {
        imageView.tag = app.key
        val cached = viewModel.cachedIcon(app)
        imageView.setImageBitmap(cached)
        if (cached != null) return
        lifecycleScope.launch {
            val icon = viewModel.loadIcon(app)
            if (imageView.tag == app.key) imageView.setImageBitmap(icon)
        }
    }
}
