package com.phamthang.base.ui.feature.weather

import com.phamthang.launcher.domain.model.weather.WeatherDetailReport

data class WeatherUiState(
    val hasLocationPermission: Boolean = false,
    val isLoading: Boolean = false,
    val report: WeatherDetailReport? = null,
    val heroBackgroundUrl: String? = null,
) {
    companion object {
        fun noPermission(): WeatherUiState = WeatherUiState(
            hasLocationPermission = false,
            isLoading = false,
            report = null,
            heroBackgroundUrl = null,
        )
    }
}
