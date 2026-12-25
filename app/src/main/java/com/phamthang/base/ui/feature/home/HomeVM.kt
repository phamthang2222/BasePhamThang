package com.phamthang.base.ui.feature.home

import androidx.lifecycle.ViewModel
import com.phamthang.base.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class HomeVM @Inject constructor() : ViewModel() {
    private val _selectedNav = MutableStateFlow(R.id.homeFragment)
    val selectedNav: StateFlow<Int> = _selectedNav.asStateFlow()

    fun setNavigation(destination: Int) {
        if (_selectedNav.value != destination) {
            _selectedNav.value = destination
        }
    }
}