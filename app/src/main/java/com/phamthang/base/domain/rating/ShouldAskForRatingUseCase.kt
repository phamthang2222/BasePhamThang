package com.phamthang.base.domain.rating

import com.phamthang.base.domain.preferences.AppPreferences
import javax.inject.Inject

/** Asks for a rating at a few chosen openings of the app, until the user has rated it. */
class ShouldAskForRatingUseCase @Inject constructor(
    private val preferences: AppPreferences
) {
    operator fun invoke(): Boolean =
        !preferences.isRated && preferences.countRatingAppear in OPENINGS_TO_ASK_AT

    private companion object {
        val OPENINGS_TO_ASK_AT = setOf(2, 5, 9)
    }
}
