package com.phamthang.base.ui.feature.hidden_apps

import android.widget.ImageView
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.common.extension.collectLifecycleFlow
import com.phamthang.base.common.extension.toast
import com.phamthang.base.databinding.ActivityHiddenAppsBinding
import com.phamthang.launcher.domain.model.app.LauncherApp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Màn Hidden apps: các app đã ẩn bằng "Hide App" trên màn Home, bấm Unhide để hiện lại. */
@AndroidEntryPoint
class HiddenAppsActivity : BaseActivity<ActivityHiddenAppsBinding>() {

    private val viewModel: HiddenAppsVM by viewModels()

    private val adapter = HiddenAppsAdapter(bindIcon = ::bindIcon, onUnhide = { viewModel.unhide(it) })

    override fun getViewBinding(): ActivityHiddenAppsBinding = ActivityHiddenAppsBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvHiddenApps.adapter = adapter
    }

    override fun bindViewModel() {
        // Chưa đọc xong danh sách thì chưa vẽ, để không nháy dòng "chưa có app nào".
        collectLifecycleFlow(viewModel.uiState) { state ->
            when (state) {
                HiddenAppsUiState.Loading -> Unit
                is HiddenAppsUiState.Ready -> {
                    adapter.submitList(state.apps)
                    binding.rvHiddenApps.isVisible = state.apps.isNotEmpty()
                    binding.tvEmpty.isVisible = state.apps.isEmpty()
                }
            }
        }
        collectLifecycleFlow(viewModel.saveFailed) { toast(getString(R.string.app_save_failed)) }
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top, bottom = systemBars.bottom)
            insets
        }
    }

    /** Gắn icon đã có sẵn, chưa có thì tải ngầm; view đã dùng cho app khác trong lúc tải thì bỏ qua. */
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
