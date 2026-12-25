package com.phamthang.base.ui.default_ui

import com.phamthang.base.ads.OnboardingAdCache
import com.phamthang.base.domain.repository.LanguagePreferencesRepository
import com.phamthang.launcher.presentation.navigation.LauncherTaskState
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DefaultUiEntryPoint {
    fun onboardingAdCache(): OnboardingAdCache
    fun languagePreferences(): LanguagePreferencesRepository
    fun launcherTaskState(): LauncherTaskState
}
