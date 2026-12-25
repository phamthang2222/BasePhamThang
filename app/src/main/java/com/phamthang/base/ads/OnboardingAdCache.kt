package com.phamthang.base.ads

import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds onboarding/splash session flags and preloaded [NativeAd] instances previously stored
 * in Activity companion objects, destroying replaced ads to prevent leaks.
 */
@Singleton
class OnboardingAdCache @Inject constructor() {
    var isShowSplashAds: Boolean = false
    var isCloseSplashAds: Boolean = false
    var isLogEventLanguageUserView: Boolean = false
    var isLogEventOnboardOpen: Boolean = false
    var isShowNativeLanguagePreloadAtSplash: Boolean = false
    var isShowNativeLanguageClickPreloadAtSplash: Boolean = false
    var isShowNativeIntroPreloadAtSplash: Boolean = false

    var nativeLanguageMainPreload: NativeAd? = null
        private set
    var nativeLanguageClickPreload: NativeAd? = null
        private set
    var nativeIntroPreload: NativeAd? = null
        private set

    fun setNativeLanguageMainPreload(ad: NativeAd?) {
        val previous = nativeLanguageMainPreload
        if (previous != null && previous !== ad) {
            previous.destroy()
        }
        nativeLanguageMainPreload = ad
    }

    fun setNativeLanguageClickPreload(ad: NativeAd?) {
        val previous = nativeLanguageClickPreload
        if (previous != null && previous !== ad) {
            previous.destroy()
        }
        nativeLanguageClickPreload = ad
    }

    fun setNativeIntroPreload(ad: NativeAd?) {
        val previous = nativeIntroPreload
        if (previous != null && previous !== ad) {
            previous.destroy()
        }
        nativeIntroPreload = ad
    }

    fun clearLanguageAds() {
        nativeLanguageMainPreload?.destroy()
        nativeLanguageMainPreload = null
        nativeLanguageClickPreload?.destroy()
        nativeLanguageClickPreload = null
        isShowNativeLanguagePreloadAtSplash = false
        isShowNativeLanguageClickPreloadAtSplash = false
    }

    fun clearIntroAds() {
        nativeIntroPreload?.destroy()
        nativeIntroPreload = null
        isShowNativeIntroPreloadAtSplash = false
    }

    fun resetSplashSession() {
        isShowSplashAds = false
        isCloseSplashAds = false
    }
}
