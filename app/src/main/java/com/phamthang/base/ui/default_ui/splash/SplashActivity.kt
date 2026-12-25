package com.phamthang.base.ui.default_ui.splash

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.vifarmer.ads.lib.Utils.NetworkUtil
import com.vifarmer.ads.lib.Utils.RemoteConfigHelper
import com.vifarmer.ads.lib.admob.Admob
import com.vifarmer.ads.lib.admob.AdmobApi
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import com.vifarmer.ads.lib.callback.AppOpenCallback
import com.vifarmer.ads.lib.callback.InterCallback
import com.vifarmer.ads.lib.callback.NativeCallback
import com.vifarmer.ads.lib.ads.splash_ads.AsyncSplash
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.phamthang.base.R
import com.phamthang.base.ads.OnboardingAdCache
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.common.Constants
import com.phamthang.base.databinding.ActivitySplashBinding
import com.phamthang.base.ui.default_ui.DefaultUiEntryPoint
import com.phamthang.base.ui.default_ui.language.LanguageStartActivity
import com.phamthang.base.ui.default_ui.welcome_back.WelcomeBackActivity
import com.phamthang.launcher.presentation.navigation.LauncherTaskState
import com.vifarmer.ads.lib.Utils.EventTrackingHelper
import com.vifarmer.ads.lib.callback.BannerCallback
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@SuppressLint("CustomSplashScreen")
@AndroidEntryPoint
class SplashActivity : BaseActivity<ActivitySplashBinding>() {
    override val allowAppOpenResume: Boolean = false

    private val onboardingAdCache: OnboardingAdCache by lazy {
        EntryPointAccessors.fromApplication(applicationContext, DefaultUiEntryPoint::class.java)
            .onboardingAdCache()
    }

    private val launcherTaskState: LauncherTaskState by lazy {
        EntryPointAccessors.fromApplication(applicationContext, DefaultUiEntryPoint::class.java)
            .launcherTaskState()
    }

    private val TAG = "SplashActivity"
    private var jsonIdAdsDefault = ""
    private var isHandleAsyncSplash = false
    private var countOpenSplash = 1L

    private var progressJob: Job? = null
    private var wasJobRunning = false
    private var timeStart = 0

    private val openCallback = object : AppOpenCallback() {
        override fun onNextAction() {
            super.onNextAction()
//            startNextAct()
        }

        override fun onAdShowedFullScreenContent() {
            super.onAdShowedFullScreenContent()
            onboardingAdCache.isShowSplashAds = true
        }

        override fun onAdImpression() {
            super.onAdImpression()
            AppOpenManager.getInstance().appOpenAdSplash = null
        }

        override fun onAdDismissedFullScreenContent() {
            super.onAdDismissedFullScreenContent()
            onboardingAdCache.isCloseSplashAds = true
        }

        override fun onAdFailedToShowFullScreenContent() {
            super.onAdFailedToShowFullScreenContent()
            onboardingAdCache.isCloseSplashAds = true
        }
    }

    private val interCallback = object : InterCallback() {
        override fun onNextAction() {
            super.onNextAction()
//            startNextAct()
        }

        override fun onAdShowedFullScreenContent() {
            super.onAdShowedFullScreenContent()
            onboardingAdCache.isShowSplashAds = true
        }

        override fun onAdImpression() {
            super.onAdImpression()
            Admob.getInstance().interstitialAdSplash = null
        }

        override fun onAdDismissedFullScreenContent() {
            super.onAdDismissedFullScreenContent()
            onboardingAdCache.isCloseSplashAds = true
        }

        override fun onAdFailedToShowFullScreenContent() {
            super.onAdFailedToShowFullScreenContent()
            onboardingAdCache.isCloseSplashAds = true
        }
    }

    override fun getViewBinding(): ActivitySplashBinding = ActivitySplashBinding.inflate(layoutInflater)

    override fun initView() {
        val isLauncherIconLaunch =
            intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
        if (isLauncherIconLaunch && !isTaskRoot) {
            finish()
            return
        }
        if (isLauncherIconLaunch && launcherTaskState.isLauncherAlive) {
            appRouter.resumeLauncherTask(this, launcherTaskState.activeTaskId)
            finish()
            suppressCloseTransition()
            return
        }
        enableEdgeToEdge()
        AsyncSplash.getInstance().setTimeSplashCheck()
        onboardingAdCache.resetSplashSession()

        EventTrackingHelper.logEvent(this, Constants.TrackingKeys.splash_open)
        countOpenSplash = RemoteConfigHelper.getInstance().get_config_long(this, "countOpenSplash") + 1
        if (countOpenSplash <= 10) {
            Log.d(TAG, "logEvent: $countOpenSplash")
            EventTrackingHelper.logEvent(this, Constants.TrackingKeys.splash_open + "_${countOpenSplash}")
        }
        RemoteConfigHelper.getInstance().set_config_long_commit(this, "countOpenSplash", countOpenSplash)
        RemoteConfigHelper.getInstance().set_config_commit(this, "isLogEventLanguageFO", false)

        if (NetworkUtil.isNetworkActive(this)) {
            handleAsyncSplashJustOnce()
        } else {
            appRouter.openNoInternet(this, fromSplash = true)
            finish()
        }
    }

    override fun onNetworkChanged(isConnected: Boolean) {
        if (!isConnected && !isFinishing) {
            appRouter.openNoInternet(this, fromSplash = true)
            finish()
        }
    }

    private fun handleAsyncSplashJustOnce() {
        if (!isHandleAsyncSplash) { //important
            AsyncSplash.getInstance().init(
                activity = this@SplashActivity,
                appOpenCallback = openCallback,
                interCallback = interCallback,
                adjustKey = getString(R.string.adjust_key),
                linkServer = getString(R.string.link_server),
                appId = getString(R.string.app_id),
                jsonIdAdsDefault = jsonIdAdsDefault
            )
            //Test TechManager
            AsyncSplash.getInstance().setAsyncSplashAds()
            AsyncSplash.getInstance().setInitWelcomeBackAboveResumeAds(WelcomeBackActivity::class.java)
            AsyncSplash.getInstance().handleAsync(
                this@SplashActivity, this@SplashActivity, lifecycleScope,
                onAsyncSplashDone = {
                    loadBannerSettingForTech{
                        preloadANativeMainLanguage()
                    }
                },
                onNoInternetAction = {
                    interCallback.onNextAction()
                }
            )
            isHandleAsyncSplash = true
        }
    }

    override fun onBackPressCustom() {

    }

    private fun preloadANativeMainLanguage() {
        Admob.getInstance().loadNativeAds(
            this,
            AdmobApi.getInstance().getListIDByName(Constants.AdsKey.native_language),
            object : NativeCallback() {
                override fun onNativeAdLoaded(nativeAd: NativeAd?) {
                    super.onNativeAdLoaded(nativeAd)
                    onboardingAdCache.setNativeLanguageMainPreload(nativeAd)
                }

                override fun onAdImpression() {
                    super.onAdImpression()
                    onboardingAdCache.isShowNativeLanguagePreloadAtSplash = true
                }
            }, Constants.RemoteKeys.native_language
        )
    }

    private fun loadBannerSettingForTech(onDone: () -> Unit) {
        var isDoneCalled = false
        val safeDone = {
            if (!isDoneCalled) {
                isDoneCalled = true
                onDone()
            }
        }
        Admob.getInstance().loadBannerAds(
            this,
            AdmobApi.getInstance().getListIDByName(Constants.AdsKey.banner_setting),
            binding.frAds,
            object : BannerCallback() {
                override fun onAdLoaded() {
                    super.onAdLoaded()
                    safeDone()
                }

                override fun onAdFailedToLoad() {
                    super.onAdFailedToLoad()
                    safeDone()
                }
            },
            {
                safeDone()
            },
            Constants.RemoteKeys.banner_setting
        )
    }

    private fun startNextAct() {
        progressJob?.cancel()

        val bundle = Bundle()
        bundle.putString(Constants.ScreenKey.SCREEN, Constants.ScreenKey.SPLASH_ACTIVITY)
        showActivity(LanguageStartActivity::class.java, bundle)
        finish()

    }

    override fun onResume() {
        super.onResume()
        if (isFinishing) return
        AsyncSplash.getInstance().checkShowSplashWhenFail()
        if (wasJobRunning || progressJob?.isActive != true) {
            startProgress(timeStart) {
                startNextAct()
            }
        }
    }

    private fun suppressCloseTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun startProgress(timeStart: Int, onComplete: () -> Unit) {
        progressJob?.cancel()

        progressJob = lifecycleScope.launch {
            for (i in timeStart..99) {
                binding.progressIndicator.progress = i
                binding.tvPercent.text = getString(R.string.loading, i)
                this@SplashActivity.timeStart = i
                delay(30.milliseconds)
            }
            onComplete()
        }
    }
}