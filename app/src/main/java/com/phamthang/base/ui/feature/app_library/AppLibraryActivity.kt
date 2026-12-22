package com.phamthang.base.ui.feature.app_library

import android.app.Dialog
import android.content.Intent
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityAppLibraryBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.launcher.library.CustomLibraryFolder
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.R as LauncherR
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AppLibraryActivity : BaseActivity<AppLibraryVM, ActivityAppLibraryBinding>() {

    private var activeDialog: Dialog? = null
    private var currentCustomFolders: List<CustomLibraryFolder> = emptyList()

    private val adapter = AppLibraryAppAdapter(
        bindIcon = ::bindIcon,
        onAppClick = ::showChooseCategorySheet,
    )

    override fun createViewModel(): Class<AppLibraryVM> = AppLibraryVM::class.java

    override fun getViewDataBinding(): ActivityAppLibraryBinding =
        ActivityAppLibraryBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvApps.adapter = adapter
        binding.rowManageLibrary.tap {
            startActivity(Intent(this, ManageLibraryActivity::class.java))
        }
        binding.btnReset.tap {
            if (binding.btnReset.isEnabled) {
                showResetDialog()
            }
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state ->
            when (state) {
                AppLibraryUiState.Loading -> {
                    binding.cardApps.isVisible = false
                    binding.tvEmpty.isVisible = false
                    updateResetButton(enabled = false)
                }

                is AppLibraryUiState.Ready -> {
                    currentCustomFolders = state.customFolders
                    adapter.submitList(state.rows)
                    binding.cardApps.isVisible = state.rows.isNotEmpty()
                    binding.tvEmpty.isVisible = state.rows.isEmpty()
                    updateResetButton(enabled = state.hasChanges)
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
                if (enabled) R.color.theme_primary else R.color.theme_text_muted,
            )
        )
    }

    private fun showChooseCategorySheet(row: AppLibraryAppRow) {
        if (activeDialog?.isShowing == true) return
        activeDialog = ChooseCategoryBottomSheet(
            context = this,
            row = row,
            customFolders = currentCustomFolders,
            bindIcon = ::bindIcon,
            onSelect = { folderRef -> viewModel.setAppFolder(row.app.key, folderRef) },
            onDismiss = { activeDialog = null },
        ).show()
    }

    private fun showResetDialog() {
        if (activeDialog?.isShowing == true) return
        activeDialog = ResetLibraryDialog(
            context = this,
            onConfirm = { viewModel.resetAll() },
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
