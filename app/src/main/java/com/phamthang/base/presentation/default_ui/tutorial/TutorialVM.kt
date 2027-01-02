package com.phamthang.base.presentation.default_ui.tutorial

import androidx.lifecycle.ViewModel
import com.phamthang.base.domain.preferences.AppPreferences
import com.phamthang.base.domain.rating.ShouldAskForRatingUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class TutorialVM @Inject constructor(
    private val preferences: AppPreferences,
    private val shouldAskForRatingUseCase: ShouldAskForRatingUseCase
) : ViewModel() {

    /** The permission screen comes only before the first visit to the home screen. */
    val needsPermissionScreen: Boolean
        get() = preferences.isFirstOpenApp

    fun shouldAskForRating(): Boolean = shouldAskForRatingUseCase()
}
