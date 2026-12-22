package com.phamthang.base.ui.feature.app_library

import android.app.Dialog
import android.widget.ImageView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityManageLibraryBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.launcher.library.BUILT_IN_FOLDER_CATEGORIES
import com.phamthang.launcher.library.CustomLibraryFolder
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.ui.titleRes
import com.phamthang.launcher.R as LauncherR
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ManageLibraryActivity : BaseActivity<ManageLibraryVM, ActivityManageLibraryBinding>() {

    private var activeSheet: Dialog? = null
    private var activeModal: Dialog? = null
    private var currentCustomFolders: List<CustomLibraryFolder> = emptyList()
    private var currentApps: List<LauncherApp> = emptyList()

    private val adapter = ManageLibraryFolderAdapter(
        onFolderClick = ::showFolderAppsSheet,
    )

    override fun createViewModel(): Class<ManageLibraryVM> = ManageLibraryVM::class.java

    override fun getViewDataBinding(): ActivityManageLibraryBinding =
        ActivityManageLibraryBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvFolders.adapter = adapter
        binding.btnAddFolder.tap {
            showAddFolderDialog()
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state ->
            when (state) {
                ManageLibraryUiState.Loading -> {
                    binding.cardFolders.isVisible = false
                    binding.layoutEmpty.isVisible = false
                }

                is ManageLibraryUiState.Ready -> {
                    currentCustomFolders = state.customFolders
                    currentApps = state.apps
                    adapter.submitList(state.folders)
                    binding.cardFolders.isVisible = state.folders.isNotEmpty()
                    binding.layoutEmpty.isVisible = state.folders.isEmpty()
                }
            }
        }
        collectLifecycleFlow(viewModel.saveFailed) {
            toast(getString(LauncherR.string.launcher_save_failed))
        }
    }

    override fun onDestroy() {
        activeModal?.dismiss()
        activeModal = null
        activeSheet?.dismiss()
        activeSheet = null
        super.onDestroy()
    }

    private fun reservedFolderNames(): Set<String> {
        val builtInNames = BUILT_IN_FOLDER_CATEGORIES.map { getString(it.titleRes) }
        return buildSet {
            addAll(builtInNames)
            add(getString(R.string.app_library_default_category))
        }
    }

    private fun showAddFolderDialog() {
        if (activeModal?.isShowing == true) return
        activeModal = AddEditFolderDialog(
            context = this,
            existingFolders = currentCustomFolders,
            reservedNames = reservedFolderNames(),
            onSave = { name -> viewModel.createFolder(name, reservedFolderNames()) },
            onDismiss = { activeModal = null },
        ).show()
    }

    private fun showRenameFolderDialog(
        folder: CustomLibraryFolder,
        onRenamed: (String) -> Unit,
    ) {
        if (activeModal?.isShowing == true) return
        activeModal = AddEditFolderDialog(
            context = this,
            existingFolders = currentCustomFolders,
            reservedNames = reservedFolderNames(),
            editingFolder = folder,
            onSave = { newName ->
                viewModel.renameFolder(folder.id, newName, reservedFolderNames())
                onRenamed(newName)
            },
            onDismiss = { activeModal = null },
        ).show()
    }

    private fun showDeleteFolderDialog(
        folder: CustomLibraryFolder,
        onDeleted: () -> Unit,
    ) {
        if (activeModal?.isShowing == true) return
        activeModal = ResetLibraryDialog(
            context = this,
            titleRes = R.string.app_library_delete_folder_title,
            messageRes = R.string.app_library_delete_folder_message,
            confirmRes = R.string.app_library_delete,
            onConfirm = {
                viewModel.deleteFolder(folder.id)
                onDeleted()
            },
            onDismiss = { activeModal = null },
        ).show()
    }

    private fun showFolderAppsSheet(row: ManageLibraryFolderRow) {
        if (activeSheet?.isShowing == true) return
        val target = viewModel.targetFor(row) ?: return
        val initialChecked = viewModel.appsInFolder(row.folderRef)
        activeSheet = FolderAppsBottomSheet(
            context = this,
            target = target,
            apps = currentApps,
            initialCheckedKeys = initialChecked,
            bindIcon = ::bindIcon,
            onSave = { checkedKeys -> viewModel.setFolderApps(row.folderRef, checkedKeys) },
            onRenameClick = { folder, onRenamed ->
                val latest = currentCustomFolders.firstOrNull { it.id == folder.id } ?: folder
                showRenameFolderDialog(latest, onRenamed)
            },
            onDeleteClick = { folder, onDeleted ->
                showDeleteFolderDialog(folder, onDeleted)
            },
            onDismiss = { activeSheet = null },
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
