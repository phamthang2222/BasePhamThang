package com.phamthang.base.ui.feature.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.repository.WeatherDetailRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WeatherVM @Inject constructor(
    private val repository: WeatherDetailRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(WeatherUiState())
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    fun checkPermissionAndLoad() {
        if (!repository.hasLocationPermission()) {
            _uiState.value = WeatherUiState.noPermission()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(hasLocationPermission = true, isLoading = true) }
            val cached = repository.loadCached()
            if (cached != null) {
                _uiState.update { it.copy(report = cached) }
            }
            fetchWeatherInternal()
        }
    }

    fun onPermissionResult(granted: Boolean) {
        if (granted) {
            refresh(force = true)
        } else {
            _uiState.value = WeatherUiState.noPermission()
        }
    }

    fun refresh(force: Boolean = true) {
        if (!repository.hasLocationPermission()) {
            _uiState.value = WeatherUiState.noPermission()
            return
        }
        if (!force && _uiState.value.report != null) {
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(hasLocationPermission = true, isLoading = true) }
            fetchWeatherInternal()
        }
    }

    private suspend fun fetchWeatherInternal() {
        repository.fetchCurrentLocationWeather()
            .onSuccess { report ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        report = report ?: it.report
                    )
                }
            }
            .onFailure {
                _uiState.update { it.copy(isLoading = false) }
            }
    }
}
