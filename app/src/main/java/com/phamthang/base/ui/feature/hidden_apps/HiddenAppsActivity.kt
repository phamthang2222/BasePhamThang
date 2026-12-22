package com.phamthang.base.ui.feature.hidden_apps

import android.widget.ImageView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityHiddenAppsBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.toast
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.R as LauncherR
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/** Màn Hidden apps: các app đã ẩn bằng "Hide App" trên màn Home, bấm Unhide để hiện lại. */
@AndroidEntryPoint
class HiddenAppsActivity : BaseActivity<HiddenAppsVM, ActivityHiddenAppsBinding>() {

    private val adapter = HiddenAppsAdapter(bindIcon = ::bindIcon, onUnhide = { viewModel.unhide(it) })

    override fun createViewModel(): Class<HiddenAppsVM> = HiddenAppsVM::class.java

    override fun getViewDataBinding(): ActivityHiddenAppsBinding = ActivityHiddenAppsBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvHiddenApps.adapter = adapter
    }

    override fun bindViewModel() {
        // Chưa đọc xong danh sách thì chưa vẽ, để không nháy dòng "chưa có app nào".
        collectLifecycleFlow(viewModel.hiddenApps.filterNotNull()) { apps ->
            adapter.submitList(apps)
            binding.rvHiddenApps.isVisible = apps.isNotEmpty()
            binding.tvEmpty.isVisible = apps.isEmpty()
        }
        collectLifecycleFlow(viewModel.saveFailed) { toast(getString(LauncherR.string.launcher_save_failed)) }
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
