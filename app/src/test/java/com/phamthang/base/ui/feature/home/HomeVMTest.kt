package com.phamthang.base.ui.feature.home

import app.cash.turbine.test
import com.phamthang.base.R
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeVMTest {

    @Test
    fun selectedNav_initialValue_isHomeFragment() {
        val vm = HomeVM()
        assertEquals(R.id.homeFragment, vm.selectedNav.value)
    }

    @Test
    fun setNavigation_updatesValueAndDeduplicatesRepeatedDestination() = runTest {
        val vm = HomeVM()

        vm.selectedNav.test {
            assertEquals(R.id.homeFragment, awaitItem())

            vm.setNavigation(R.id.homeFragment)
            expectNoEvents()

            vm.setNavigation(R.id.statisticFragment)
            assertEquals(R.id.statisticFragment, awaitItem())

            vm.setNavigation(R.id.statisticFragment)
            expectNoEvents()

            vm.setNavigation(R.id.settingsFragment)
            assertEquals(R.id.settingsFragment, awaitItem())
        }
    }
}
