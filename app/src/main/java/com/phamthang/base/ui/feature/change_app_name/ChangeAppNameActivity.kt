package com.phamthang.base.ui.feature.change_app_name

import android.app.Dialog
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityChangeAppNameBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.R as LauncherR
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ChangeAppNameActivity : BaseActivity<ChangeAppNameVM, ActivityChangeAppNameBinding>() {

    private var activeDialog: Dialog? = null

    private val adapter = ChangeAppNameAdapter(
        bindIcon = ::bindIcon,
        onAppClick = ::showEditDialog,
    )

    override fun createViewModel(): Class<ChangeAppNameVM> = ChangeAppNameVM::class.java

    override fun getViewDataBinding(): ActivityChangeAppNameBinding =
        ActivityChangeAppNameBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvApps.adapter = adapter
        binding.btnReset.tap {
            if (binding.btnReset.isEnabled) {
                showResetDialog()
            }
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state ->
            when (state) {
                ChangeAppNameUiState.Loading -> {
                    binding.cardApps.isVisible = false
                    binding.tvEmpty.isVisible = false
                    updateResetButton(enabled = false)
                }

                is ChangeAppNameUiState.Ready -> {
                    adapter.submitApps(state.apps)
                    binding.cardApps.isVisible = state.apps.isNotEmpty()
                    binding.tvEmpty.isVisible = state.apps.isEmpty()
                    updateResetButton(enabled = state.hasCustomNames)
                }
            }
        }
        collectLifecycleFlow(viewModel.saveFailed) {
            toast(getString(LauncherR.string.launcher_save_failed))
        }
    }

    override fun onDestroy() {
        activeDialog?.dismiss()
        activeDialog = null
        super.onDestroy()
    }

    private fun updateResetButton(enabled: Boolean) {
        binding.btnReset.isEnabled = enabled
        binding.btnReset.setTextColor(
            ContextCompat.getColor(
                this,
                if (enabled) R.color.theme_primary else R.color.theme_text_muted
            )
        )
    }

    private fun showEditDialog(app: LauncherApp) {
        if (activeDialog?.isShowing == true) return
        activeDialog = EditAppNameDialog(
            context = this,
            app = app,
            onSave = { newName -> viewModel.rename(app, newName) },
            onDismiss = { activeDialog = null },
        ).show()
    }

    private fun showResetDialog() {
        if (activeDialog?.isShowing == true) return
        activeDialog = ResetAppNamesDialog(
            context = this,
            onConfirmReset = { viewModel.resetAll() },
            onDismiss = { activeDialog = null },
        ).show()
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
