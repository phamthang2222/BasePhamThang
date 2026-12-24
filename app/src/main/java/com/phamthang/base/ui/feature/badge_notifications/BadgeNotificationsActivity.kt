package com.phamthang.base.ui.feature.badge_notifications

import android.content.Intent
import android.provider.Settings
import android.widget.ImageView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityBadgeNotificationsBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import com.phamthang.launcher.domain.model.app.LauncherApp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BadgeNotificationsActivity :
    BaseActivity<BadgeNotificationsVM, ActivityBadgeNotificationsBinding>() {

    private val allowedAdapter = BadgeAppAdapter(
        bindIcon = ::bindIcon,
        onAppClick = ::openAppDetail,
    )

    private val notAllowedAdapter = BadgeAppAdapter(
        bindIcon = ::bindIcon,
        onAppClick = ::openAppDetail,
    )

    override fun createViewModel(): Class<BadgeNotificationsVM> = BadgeNotificationsVM::class.java

    override fun getViewDataBinding(): ActivityBadgeNotificationsBinding =
        ActivityBadgeNotificationsBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rvAllowed.adapter = allowedAdapter
        binding.rvNotAllowed.adapter = notAllowedAdapter
        binding.btnOpenSetting.tap {
            openNotificationListenerSettings()
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state ->
            when (state) {
                BadgeNotificationsUiState.Loading -> {
                    binding.cardPermissionBanner.isVisible = false
                    binding.sectionAllowed.isVisible = false
                    binding.sectionNotAllowed.isVisible = false
                    binding.tvEmpty.isVisible = false
                }

                is BadgeNotificationsUiState.Ready -> {
                    binding.cardPermissionBanner.isVisible = !state.isAccessGranted
                    allowedAdapter.submitApps(state.allowedApps)
                    notAllowedAdapter.submitApps(state.notAllowedApps)
                    val hasAllowed = state.allowedApps.isNotEmpty()
                    val hasNotAllowed = state.notAllowedApps.isNotEmpty()
                    binding.sectionAllowed.isVisible = hasAllowed
                    binding.sectionNotAllowed.isVisible = hasNotAllowed
                    binding.tvEmpty.isVisible = !hasAllowed && !hasNotAllowed
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAccessStatus()
    }

    private fun openNotificationListenerSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    private fun openAppDetail(app: LauncherApp) {
        startActivity(
            AppBadgeDetailActivity.createIntent(
                context = this,
                packageName = app.packageName,
                appKey = app.key,
                appLabel = app.label,
            )
        )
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
