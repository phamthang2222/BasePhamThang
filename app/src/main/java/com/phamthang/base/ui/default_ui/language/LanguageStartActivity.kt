package com.phamthang.base.ui.default_ui.language

import android.view.View
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import com.phamthang.base.R
import com.phamthang.base.ads.AdsHelper
import com.phamthang.base.ads.NativeType
import com.phamthang.base.ads.OnboardingAdCache
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.common.Constants
import com.phamthang.base.common.Constants.AdsKey.inter_splash
import com.phamthang.base.common.Constants.AdsKey.native_intro
import com.phamthang.base.common.extension.getLocalizedString
import com.phamthang.base.common.extension.setEnableState
import com.phamthang.base.common.extension.tap
import com.phamthang.base.databinding.ActivityLanguageBinding
import com.phamthang.base.domain.repository.LanguagePreferencesRepository
import com.phamthang.base.platform.locale.LocaleHelper
import com.phamthang.base.ui.default_ui.DefaultUiEntryPoint
import com.phamthang.base.ui.default_ui.language.adapter.LanguageAdapter
import com.phamthang.base.ui.default_ui.language.model.LanguageModel
import com.phamthang.base.ui.default_ui.language.model.LanguageSubModel
import com.phamthang.base.ui.default_ui.tutorial.TutorialActivity
import com.vifarmer.ads.lib.Utils.EventTrackingHelper
import com.vifarmer.ads.lib.Utils.RemoteConfigHelper
import com.vifarmer.ads.lib.admob.Admob
import com.vifarmer.ads.lib.admob.AdmobApi
import com.vifarmer.ads.lib.callback.InterCallback
import com.vifarmer.ads.lib.callback.NativeCallback
import com.vifarmer.ads.lib.organic.TechManager
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@AndroidEntryPoint
class LanguageStartActivity : BaseActivity<ActivityLanguageBinding>() {

    private val entryPoint: DefaultUiEntryPoint by lazy {
        EntryPointAccessors.fromApplication(applicationContext, DefaultUiEntryPoint::class.java)
    }

    private val onboardingAdCache: OnboardingAdCache by lazy {
        entryPoint.onboardingAdCache()
    }

    private val languagePreferences: LanguagePreferencesRepository by lazy {
        entryPoint.languagePreferences()
    }

    private var adapter: LanguageAdapter? = null
    private var model: Any? = null
    private var isChooseLanguage = false
    private var resumeAdJob: Job? = null
    private val TAG = "LanguageStartActivity"
    private var countOpenSplash = 1L
    private var isNativeMainIntroPreloaded = false

    override fun getViewBinding(): ActivityLanguageBinding = ActivityLanguageBinding.inflate(layoutInflater)

    override fun initView() {
        countOpenSplash = RemoteConfigHelper.getInstance().get_config_long(this, "countOpenSplash")
        if (!RemoteConfigHelper.getInstance().get_config(this, "isLogEventLanguageFO")) {
            EventTrackingHelper.logEvent(this, Constants.TrackingKeys.language_fo_open)
            if (countOpenSplash <= 10) {
                EventTrackingHelper.logEvent(this, Constants.TrackingKeys.language_fo_open + "_${countOpenSplash}")
                RemoteConfigHelper.getInstance().set_config(this, "isLogEventLanguageFO", true)
            }
        }

        binding.ivDone.setEnableState(false, R.drawable.ic_tick_off, R.drawable.ic_tick_on)
        binding.ivBack.tap {
            onBackPressCustom()
        }
        setUpListLang()
        preloadANativeClickLanguage()
    }

    override fun onBackPressCustom() {
        finishAffinity()
    }

    override fun onResume() {
        super.onResume()
        resumeAdJob?.cancel()
        resumeAdJob = lifecycleScope.launch {
            delay(1_000.milliseconds)
            showNativeLanguagePreloadAtSplash()
            val shouldLogUserView = if (onboardingAdCache.isShowSplashAds) {
                onboardingAdCache.isCloseSplashAds
            } else {
                true
            }
            if (shouldLogUserView && countOpenSplash <= 10 && !onboardingAdCache.isLogEventLanguageUserView) {
                EventTrackingHelper.logEvent(this@LanguageStartActivity, "language_user_view_$countOpenSplash")
                EventTrackingHelper.logEvent(this@LanguageStartActivity, "language_user_view")
                onboardingAdCache.isLogEventLanguageUserView = true
            }
        }
    }

    override fun onPause() {
        super.onPause()
        resumeAdJob?.cancel()
        resumeAdJob = null
    }

    override fun onDestroy() {
        if (isFinishing) {
            onboardingAdCache.clearLanguageAds()
        }
        super.onDestroy()
    }

    private fun setUpListLang() {
        val nativeManager = AdsHelper.loadNative(
            activity = this,
            lifecycleOwner = this,
            frAds = binding.frAds,
            remoteKeyMain = Constants.RemoteKeys.native_language,
            remoteKeySecondary = Constants.RemoteKeys.native_language_2,
            type = NativeType.NATIVE_LARGE_ABOVE,
            enableCtaZoomAnimation = true
        )

        adapter = LanguageAdapter(
            setLanguageDefault(),
            onClickSubLanguage = {
                EventTrackingHelper.logEvent(this, Constants.TrackingKeys.language_fo_choose)
                if (!isChooseLanguage) {
                    if (countOpenSplash <= 10) {
                        EventTrackingHelper.logEvent(this, Constants.TrackingKeys.language_fo_choose + "_${countOpenSplash}")
                    }
                }
                isChooseLanguage = true
                binding.ivDone.setEnableState(true, R.drawable.ic_tick_off, R.drawable.ic_tick_on)
                model = it
                translate(it.isoLanguage)
                preloadANativeMainIntro()
            },
            onClickDropDown = {
                nativeManager.cancelAutoReloadNative()
                showNativeLanguageClickPreloadAtSplash()
                preloadANativeMainIntro()
            },
            onClickSingleLanguage = {
                binding.ivDone.setEnableState(true, R.drawable.ic_tick_off, R.drawable.ic_tick_on)
                model = it
                translate(it.isoLanguage)
                nativeManager.cancelAutoReloadNative()
                showNativeLanguageClickPreloadAtSplash()
                preloadANativeMainIntro()
            }
        )
        binding.rclLanguage.adapter = adapter
    }

    private fun setLanguageDefault(): List<LanguageModel> {
        return LanguageCatalog.listLanguage()
    }

    private fun showNativeLanguageClickPreloadAtSplash() {
        val clickAd = onboardingAdCache.nativeLanguageClickPreload
        if (clickAd != null &&
            !onboardingAdCache.isShowNativeLanguageClickPreloadAtSplash &&
            Admob.getInstance().checkCondition(this, Constants.RemoteKeys.native_click)
        ) {
            val adView: NativeAdView = layoutInflater.inflate(R.layout.native_large_ads_with_button_above, binding.frAds, false) as NativeAdView
            binding.frAds.addView(adView)
            Admob.getInstance().populateNativeAdView(clickAd, adView)
        }
    }

    private fun preloadANativeClickLanguage() {
        Admob.getInstance().loadNativeAds(
            this,
            AdmobApi.getInstance().getListIDByName(Constants.AdsKey.native_click),
            object : NativeCallback() {
                override fun onNativeAdLoaded(nativeAd: NativeAd?) {
                    super.onNativeAdLoaded(nativeAd)
                    onboardingAdCache.setNativeLanguageClickPreload(nativeAd)
                }

                override fun onAdImpression() {
                    super.onAdImpression()
                    onboardingAdCache.isShowNativeLanguageClickPreloadAtSplash = true
                }
            }, Constants.RemoteKeys.native_click
        )
    }

    fun ivDone(v: View) {
        if (model == null) return
        showInterAndNextAct()
    }

    private fun showInterAndNextAct() {
        if (
            Admob.getInstance().checkCondition(this@LanguageStartActivity, inter_splash) &&
            !TechManager.getInstance().isTech(this@LanguageStartActivity) &&
            Admob.getInstance().interstitialAdSplashHigh != null
        ) {
            Admob.getInstance().showInterAds(this@LanguageStartActivity, Admob.getInstance().interstitialAdSplashHigh, object : InterCallback() {
                override fun onNextAction() {
                    super.onNextAction()
                    startNextAct()
                }
            }, false, Constants.RemoteKeys.inter_splash)
        } else if (
            Admob.getInstance().checkCondition(this@LanguageStartActivity, inter_splash) &&
            !TechManager.getInstance().isTech(this@LanguageStartActivity) &&
            Admob.getInstance().interstitialAdSplash != null
        ) {
            Admob.getInstance().showInterAds(this@LanguageStartActivity, Admob.getInstance().interstitialAdSplash, object : InterCallback() {
                override fun onNextAction() {
                    super.onNextAction()
                    startNextAct()
                }
            }, false, Constants.RemoteKeys.inter_splash)
        } else {
            startNextAct()
        }
    }

    private fun startNextAct() {
        val selected = model ?: return
        EventTrackingHelper.logEvent(this, Constants.TrackingKeys.language_fo_save_click)
        if (countOpenSplash < 11) EventTrackingHelper.logEvent(this, "language_fo_save_click_$countOpenSplash")
        languagePreferences.markLanguageOpened()
        when (selected) {
            is LanguageSubModel -> languagePreferences.saveLanguage(selected.isoLanguage, selected.languageName)
            is LanguageModel -> languagePreferences.saveLanguage(selected.isoLanguage, selected.languageName)
            else -> return
        }
        LocaleHelper.setLocale(this)
        showActivity(TutorialActivity::class.java, null)
        finish()
    }

    private fun showNativeLanguagePreloadAtSplash() {
        val mainAd = onboardingAdCache.nativeLanguageMainPreload
        if (mainAd != null && !onboardingAdCache.isShowNativeLanguagePreloadAtSplash) {
            val adView: NativeAdView = layoutInflater.inflate(R.layout.native_large_ads_with_button_above, binding.frAds, false) as NativeAdView
            binding.frAds.addView(adView)
            Admob.getInstance().populateNativeAdView(mainAd, adView)
        }
    }

    private fun preloadANativeMainIntro() {
        if (isNativeMainIntroPreloaded) return
        isNativeMainIntroPreloaded = true
        if (!TechManager.getInstance().isTech(this)) {
            Admob.getInstance().loadNativeAds(
                this,
                AdmobApi.getInstance().getListIDByName(native_intro),
                object : NativeCallback() {
                    override fun onNativeAdLoaded(nativeAd: NativeAd?) {
                        super.onNativeAdLoaded(nativeAd)
                        onboardingAdCache.setNativeIntroPreload(nativeAd)
                    }

                    override fun onAdImpression() {
                        super.onAdImpression()
                        onboardingAdCache.isShowNativeIntroPreloadAtSplash = true
                    }
                }, native_intro
            )
        }
    }

    private fun translate(code: String) {
        val isArabic = code == "ar"
        window.decorView.layoutDirection = if (isArabic) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

        binding.tvHeader.text = getLocalizedString(code, R.string.please_select_language_to_continue)
        binding.tvLanguage.text = getLocalizedString(code, R.string.language)
        binding.tvTitleApply.text = getLocalizedString(code, R.string.title_apply_lfo)
        binding.tvContentApply.text = getLocalizedString(code, R.string.apply_lfo)
    }
}