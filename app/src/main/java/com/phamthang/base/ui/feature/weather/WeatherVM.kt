package com.phamthang.base.ui.feature.weather

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.extention.logDebug
import com.phamthang.base.extention.logError
import com.phamthang.base.model.WeatherThumbnail
import com.phamthang.base.repository.WeatherThumbnailRepository
import com.phamthang.launcher.domain.repository.WeatherDetailRepository
import dagger.hilt.android.lifecycle.HiltViewModel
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

    private val _uiState = MutableStateFlow(WeatherUiState())
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private var thumbnails: List<WeatherThumbnail> = emptyList()

    init {
        loadThumbnails()
    }

    fun checkPermissionAndLoad() {
        if (!repository.hasLocationPermission()) {
            _uiState.value = WeatherUiState.noPermission()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(hasLocationPermission = true, isLoading = true) }
            val cached = repository.loadCached()
            if (cached != null) {
                _uiState.update {
                    it.copy(
                        report = cached,
                        heroBackgroundUrl = WeatherThumbnailMatcher.matchUrl(cached, thumbnails),
                    )
                }
            }
            if (thumbnails.isEmpty()) {
                loadThumbnails()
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
            if (thumbnails.isEmpty()) {
                loadThumbnails()
            }
            fetchWeatherInternal()
        }
    }

    private fun loadThumbnails() {
        viewModelScope.launch {
            thumbnailRepository.getThumbnails().onSuccess { list ->
                logDebug("loadThumbnails","list: $list")
                thumbnails = list
                _uiState.update { state ->
                    val matchedUrl = state.report?.let {
                        WeatherThumbnailMatcher.matchUrl(it, list)
                    }
                    Log.d(TAG_HERO_BG, "Thumbnails loaded count=${list.size}, condition=${state.report?.condition}, matchedUrl=$matchedUrl")
                    state.copy(heroBackgroundUrl = matchedUrl)
                }
            }.onFailure { error ->
                logError("loadThumbnails","ERROR")
                Log.e(TAG_HERO_BG, "loadThumbnails failed", error)
            }
        }
    }

    private suspend fun fetchWeatherInternal() {
        repository.fetchCurrentLocationWeather()
            .onSuccess { report ->
                _uiState.update { state ->
                    val nextReport = report ?: state.report
                    val matchedUrl = nextReport?.let {
                        WeatherThumbnailMatcher.matchUrl(it, thumbnails)
                    }
                    Log.d(TAG_HERO_BG, "Weather fetched condition=${nextReport?.condition}, thumbnails=${thumbnails.size}, matchedUrl=$matchedUrl")
                    state.copy(
                        isLoading = false,
                        report = nextReport,
                        heroBackgroundUrl = matchedUrl,
                    )
                }
            }
            .onFailure { error ->
                Log.e(TAG_HERO_BG, "fetchWeatherInternal failed", error)
                _uiState.update { it.copy(isLoading = false) }
            }
    }

    private companion object {
        const val TAG_HERO_BG = "WeatherHeroBg"
    }
}
