package com.phamthang.base.ui.feature.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.logic.WeatherThumbnailMatcher
import com.phamthang.base.domain.model.WeatherThumbnail
import com.phamthang.base.domain.repository.WeatherThumbnailRepository
import com.phamthang.launcher.domain.repository.WeatherDetailRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WeatherVM @Inject constructor(
    private val repository: WeatherDetailRepository,
    private val thumbnailRepository: WeatherThumbnailRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<WeatherUiState>(WeatherUiState.NoPermission)
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private val thumbnails = MutableStateFlow<List<WeatherThumbnail>>(emptyList())
    private var thumbnailLoadJob: Job? = null

    init {
        loadThumbnails()
    }

    fun checkPermissionAndLoad() {
        if (!repository.hasLocationPermission()) {
            _uiState.value = WeatherUiState.NoPermission
            return
        }
        viewModelScope.launch {
            _uiState.update { state ->
                if (state is WeatherUiState.Ready) {
                    state.copy(isLoading = true)
                } else {
                    WeatherUiState.Ready(isLoading = true)
                }
            }
            val cached = repository.loadCached()
            if (cached != null) {
                _uiState.update { state ->
                    if (state is WeatherUiState.Ready) {
                        state.copy(
                            report = cached,
                            heroBackgroundUrl = WeatherThumbnailMatcher.matchUrl(cached, thumbnails.value),
                        )
                    } else {
                        state
                    }
                }
            }
            if (thumbnails.value.isEmpty()) {
                loadThumbnails()
            }
            fetchWeatherInternal()
        }
    }

    fun onPermissionResult(granted: Boolean) {
        if (granted) {
            refresh(force = true)
        } else {
            _uiState.value = WeatherUiState.NoPermission
        }
    }

    fun refresh(force: Boolean = true) {
        if (!repository.hasLocationPermission()) {
            _uiState.value = WeatherUiState.NoPermission
            return
        }
        val current = _uiState.value
        if (!force && current is WeatherUiState.Ready && current.report != null) {
            return
        }
        viewModelScope.launch {
            _uiState.update { state ->
                if (state is WeatherUiState.Ready) {
                    state.copy(isLoading = true)
                } else {
                    WeatherUiState.Ready(isLoading = true)
                }
            }
            if (thumbnails.value.isEmpty()) {
                loadThumbnails()
            }
            fetchWeatherInternal()
        }
    }

    private fun loadThumbnails() {
        if (thumbnailLoadJob?.isActive == true) return
        thumbnailLoadJob = viewModelScope.launch {
            thumbnailRepository.getThumbnails().onSuccess { list ->
                thumbnails.value = list
                _uiState.update { state ->
                    if (state is WeatherUiState.Ready) {
                        val matchedUrl = state.report?.let {
                            WeatherThumbnailMatcher.matchUrl(it, list)
                        }
                        state.copy(heroBackgroundUrl = matchedUrl)
                    } else {
                        state
                    }
                }
            }
        }
    }

    private suspend fun fetchWeatherInternal() {
        repository.fetchCurrentLocationWeather()
            .onSuccess { report ->
                _uiState.update { state ->
                    if (state is WeatherUiState.Ready) {
                        val nextReport = report ?: state.report
                        val matchedUrl = nextReport?.let {
                            WeatherThumbnailMatcher.matchUrl(it, thumbnails.value)
                        }
                        state.copy(
                            isLoading = false,
                            report = nextReport,
                            heroBackgroundUrl = matchedUrl,
                        )
                    } else {
                        state
                    }
                }
            }
            .onFailure {
                _uiState.update { state ->
                    if (state is WeatherUiState.Ready) {
                        state.copy(isLoading = false)
                    } else {
                        state
                    }
                }
            }
    }
}
