package com.phamthang.base.ui.feature.general

import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.common.Constants
import com.phamthang.base.common.extension.tap
import com.phamthang.base.databinding.ActivityGeneralBinding
import com.phamthang.base.databinding.IncludeSettingRowBinding
import com.phamthang.base.platform.locale.LocaleHelper
import com.phamthang.base.platform.system.DefaultLauncherRequester
import com.phamthang.base.platform.system.policy
import com.phamthang.base.platform.system.shareApp
import com.phamthang.base.rate.showRate
import com.phamthang.base.ui.default_ui.language.LanguageCatalog
import com.phamthang.base.ui.default_ui.language.LanguageSettingActivity
import com.vifarmer.ads.lib.Utils.EventTrackingHelper
import dagger.hilt.android.AndroidEntryPoint

/** Màn General: đặt launcher mặc định, đổi ngôn ngữ, đánh giá, chia sẻ và chính sách bảo mật. */
@AndroidEntryPoint
class GeneralActivity : BaseActivity<ActivityGeneralBinding>() {

    private val defaultLauncherRequester = DefaultLauncherRequester(this)

    override fun getViewBinding(): ActivityGeneralBinding = ActivityGeneralBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        bindRow(binding.rowDefaultLauncher, R.drawable.ic_general_default_launcher, R.string.general_default_launcher) {
            defaultLauncherRequester.request()
        }
        bindRow(binding.rowLanguage, R.drawable.ic_general_language, R.string.language) {
            EventTrackingHelper.logEvent(this, Constants.TrackingKeys.setting_language_click)
            showActivity(LanguageSettingActivity::class.java, null)
        }
        bindRow(binding.rowRate, R.drawable.ic_general_rate, R.string.label_rate) { rateApp() }
        bindRow(binding.rowShare, R.drawable.ic_general_share, R.string.label_share) {
            EventTrackingHelper.logEvent(this, Constants.TrackingKeys.setting_share_click)
            shareApp()
        }
        bindRow(binding.rowPrivacyPolicy, R.drawable.ic_general_policy, R.string.general_privacy_policy) {
            EventTrackingHelper.logEvent(this, Constants.TrackingKeys.setting_policy_click)
            policy()
        }
        binding.rowLanguage.tvValue.isVisible = true
        binding.rowLanguage.tvValue.text = currentLanguageName()
        renderRateRow()
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top, bottom = systemBars.bottom)
            insets
        }
    }

    private fun bindRow(
        row: IncludeSettingRowBinding,
        @DrawableRes iconRes: Int,
        @StringRes titleRes: Int,
        onClick: () -> Unit,
    ) {
        row.ivIcon.setImageResource(iconRes)
        row.tvTitle.setText(titleRes)
        row.root.tap { _: View? -> onClick() }
    }

    /** Mở hộp thoại đánh giá; đánh giá xong thì không mời lại nữa. */
    private fun rateApp() = showRate(appPreferences = appPreferences, onSuccess = ::renderRateRow, onDismiss = {})

    /** Đã đánh giá rồi thì ẩn dòng Rate. */
    private fun renderRateRow() {
        val canRate = !appPreferences.isRated
        binding.rowRate.root.isVisible = canRate
        binding.dividerRate.isVisible = canRate
    }

    /** Tên ngôn ngữ đã chọn trong app, ví dụ "English (US)"; chưa chọn thì là ngôn ngữ của máy. */
    private fun currentLanguageName(): String {
        LocaleHelper.getPreLanguageName(this).takeIf { it.isNotBlank() }?.let { return it }
        val iso = LocaleHelper.getPreLanguage(this)
        return LanguageCatalog.listLanguage().firstOrNull { it.isoLanguage == iso }?.languageName
            ?: resources.configuration.locales[0].displayLanguage
    }
}
