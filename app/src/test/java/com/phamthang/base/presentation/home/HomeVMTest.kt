package com.phamthang.base.presentation.home

import app.cash.turbine.test
import com.phamthang.base.R
import com.phamthang.base.domain.preferences.FakeAppPreferences
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HomeVMTest {

    @Test
    fun `opening home counts the visit and ends the first opening`() {
        val preferences = FakeAppPreferences(isFirstOpenApp = true, countRatingAppear = 1)

        HomeVM(preferences)

        assertEquals(2, preferences.countRatingAppear)
        assertFalse(preferences.isFirstOpenApp)
    }

    @Test
    fun `choosing a tab changes the state once`() = runTest {
        val viewModel = HomeVM(FakeAppPreferences())

        viewModel.uiState.test {
            assertEquals(R.id.homeFragment, awaitItem().selectedDestinationId)
            viewModel.setNavigation(R.id.settingsFragment)
            assertEquals(R.id.settingsFragment, awaitItem().selectedDestinationId)
            viewModel.setNavigation(R.id.settingsFragment)
            expectNoEvents()
        }
    }
}
