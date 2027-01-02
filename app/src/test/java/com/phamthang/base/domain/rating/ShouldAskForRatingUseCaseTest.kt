package com.phamthang.base.domain.rating

import com.phamthang.base.domain.preferences.FakeAppPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ShouldAskForRatingUseCaseTest {

    @Test
    fun `asks only at the second, fifth and ninth opening`() {
        val asked = (1..12).filter { opening ->
            ShouldAskForRatingUseCase(FakeAppPreferences(countRatingAppear = opening))()
        }

        assertEquals(listOf(2, 5, 9), asked)
    }

    @Test
    fun `never asks a user who has rated`() {
        val preferences = FakeAppPreferences(countRatingAppear = 2, isRated = true)

        assertFalse(ShouldAskForRatingUseCase(preferences)())
    }
}
