package com.phamthang.base.ui.feature.badge_notifications

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityAppBadgeDetailBinding
import com.phamthang.base.databinding.IncludeBadgeCategoryRowBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import com.phamthang.base.extention.toast
import com.phamthang.launcher.badge.AppBadgeConfig
import com.phamthang.launcher.badge.NotificationBucket
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.R as LauncherR
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AppBadgeDetailActivity :
    BaseActivity<AppBadgeDetailVM, ActivityAppBadgeDetailBinding>() {

    override fun createViewModel(): Class<AppBadgeDetailVM> = AppBadgeDetailVM::class.java

    override fun getViewDataBinding(): ActivityAppBadgeDetailBinding =
        ActivityAppBadgeDetailBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        binding.rowAllowAccess.tap { viewModel.toggleMaster() }
        binding.ivMasterSwitch.tap { viewModel.toggleMaster() }

        setupCategoryRow(
            rowBinding = binding.rowRealtime,
            iconRes = R.drawable.ic_badge_realtime,
            titleRes = R.string.badge_notif_bucket_realtime,
            descRes = R.string.badge_notif_bucket_realtime_desc,
            bucket = NotificationBucket.REAL_TIME,
            showDivider = true,
        )
        setupCategoryRow(
            rowBinding = binding.rowConversations,
            iconRes = R.drawable.ic_badge_conversations,
            titleRes = R.string.badge_notif_bucket_conversations,
            descRes = R.string.badge_notif_bucket_conversations_desc,
            bucket = NotificationBucket.CONVERSATIONS,
            showDivider = true,
        )
        setupCategoryRow(
            rowBinding = binding.rowNotifications,
            iconRes = R.drawable.ic_badge_notifications,
            titleRes = R.string.badge_notif_bucket_notifications,
            descRes = R.string.badge_notif_bucket_notifications_desc,
            bucket = NotificationBucket.NOTIFICATIONS,
            showDivider = true,
        )
        setupCategoryRow(
            rowBinding = binding.rowSilent,
            iconRes = R.drawable.ic_badge_silent,
            titleRes = R.string.badge_notif_bucket_silent,
            descRes = R.string.badge_notif_bucket_silent_desc,
            bucket = NotificationBucket.SILENT,
            showDivider = false,
        )
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state ->
            when (state) {
                AppBadgeDetailUiState.Invalid -> finish()
                is AppBadgeDetailUiState.Ready -> {
                    binding.tvAppName.text = state.appLabel
                    state.app?.let(::bindAppIcon)
                    renderConfig(state.config)
                }
            }
        }
        collectLifecycleFlow(viewModel.saveFailed) {
            toast(getString(LauncherR.string.launcher_save_failed))
        }
    }

    private fun setupCategoryRow(
        rowBinding: IncludeBadgeCategoryRowBinding,
        @DrawableRes iconRes: Int,
        @StringRes titleRes: Int,
        @StringRes descRes: Int,
        bucket: NotificationBucket,
        showDivider: Boolean,
    ) {
        rowBinding.ivCategoryIcon.setImageResource(iconRes)
        rowBinding.tvCategoryTitle.setText(titleRes)
        rowBinding.tvCategoryDesc.setText(descRes)
        rowBinding.divider.isVisible = showDivider
        rowBinding.root.tap {
            viewModel.toggleBucket(bucket)
        }
    }

    private fun renderConfig(config: AppBadgeConfig) {
        binding.ivMasterSwitch.setImageResource(
            if (config.enabled) R.drawable.ic_home_layout_switch_on
            else R.drawable.ic_home_layout_switch_off
        )
        renderCategoryRow(binding.rowRealtime, config, NotificationBucket.REAL_TIME)
        renderCategoryRow(binding.rowConversations, config, NotificationBucket.CONVERSATIONS)
        renderCategoryRow(binding.rowNotifications, config, NotificationBucket.NOTIFICATIONS)
        renderCategoryRow(binding.rowSilent, config, NotificationBucket.SILENT)
    }

    private fun renderCategoryRow(
        rowBinding: IncludeBadgeCategoryRowBinding,
        config: AppBadgeConfig,
        bucket: NotificationBucket,
    ) {
        val masterEnabled = config.enabled
        val isChecked = bucket in config.buckets
        rowBinding.root.isEnabled = masterEnabled
        rowBinding.root.isClickable = masterEnabled
        rowBinding.root.alpha = if (masterEnabled) 1f else DISABLED_ROW_ALPHA
        rowBinding.ivCheck.setImageResource(
            when {
                !masterEnabled && isChecked -> R.drawable.ic_badge_check_disabled
                masterEnabled && isChecked -> R.drawable.ic_badge_check_on
                else -> R.drawable.ic_badge_check_off
            }
        )
    }

    private fun bindAppIcon(app: LauncherApp) {
        if (binding.ivAppIcon.tag == app.key) return
        binding.ivAppIcon.tag = app.key
        val cached = viewModel.cachedIcon(app)
        binding.ivAppIcon.setImageBitmap(cached)
        if (cached != null) return
        lifecycleScope.launch {
            val icon = viewModel.loadIcon(app)
            if (binding.ivAppIcon.tag == app.key) {
                binding.ivAppIcon.setImageBitmap(icon)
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
        const val EXTRA_PACKAGE_NAME = "extra_badge_package_name"
        const val EXTRA_APP_KEY = "extra_badge_app_key"
        const val EXTRA_APP_LABEL = "extra_badge_app_label"
        private const val DISABLED_ROW_ALPHA = 0.45f

        fun createIntent(
            context: Context,
            packageName: String,
            appKey: String,
            appLabel: String,
        ): Intent = Intent(context, AppBadgeDetailActivity::class.java).apply {
            putExtra(EXTRA_PACKAGE_NAME, packageName)
            putExtra(EXTRA_APP_KEY, appKey)
            putExtra(EXTRA_APP_LABEL, appLabel)
        }
    }
}
