package com.phamthang.base.ui.feature.weather

import com.phamthang.launcher.domain.model.weather.WeatherDetailReport

sealed interface WeatherUiState {
    data object NoPermission : WeatherUiState
    data class Ready(
        val isLoading: Boolean = false,
        val report: WeatherDetailReport? = null,
        val heroBackgroundUrl: String? = null,
    ) : WeatherUiState
}
