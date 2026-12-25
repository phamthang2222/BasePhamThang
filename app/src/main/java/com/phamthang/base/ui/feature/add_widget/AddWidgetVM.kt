package com.phamthang.base.ui.feature.add_widget

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.repository.BatteryStatusProvider
import com.phamthang.launcher.common.Clock
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.domain.model.calendar.CalendarState
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.CalendarRepository
import com.phamthang.launcher.domain.repository.WeatherRepository
import com.phamthang.launcher.domain.repository.WidgetPrefsRepository
import com.phamthang.launcher.domain.usecase.ComputeSuggestedAppsUseCase
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddWidgetUiState(
    val snapshot: WidgetSnapshot = WidgetSnapshot(),
)

@HiltViewModel
class AddWidgetVM @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val appRepository: AppRepository,
    private val weatherRepository: WeatherRepository,
    private val calendarRepository: CalendarRepository,
    private val widgetPrefsRepository: WidgetPrefsRepository,
    private val computeSuggestedApps: ComputeSuggestedAppsUseCase,
    private val batteryStatusProvider: BatteryStatusProvider,
    private val clock: Clock,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    val targetPage: Int = savedStateHandle.get<Int>(AddWidgetActivity.EXTRA_TARGET_PAGE) ?: 0

    private val _uiState = MutableStateFlow(
        AddWidgetUiState(
            snapshot = WidgetSnapshot(
                nowMillis = clock.nowMillis(),
                battery = batteryStatusProvider.readBatteryInfo(),
                weather = weatherRepository.state.value,
            ),
        ),
    )
    val uiState: StateFlow<AddWidgetUiState> = _uiState.asStateFlow()

    private val recentAppKeys = MutableStateFlow<List<String>>(emptyList())

    init {
        loadSnapshotData()
    }

    private fun loadSnapshotData() {
        viewModelScope.launch(ioDispatcher) {
            val photos = widgetPrefsRepository.getPhotoUris()
            val recent = widgetPrefsRepository.getRecentAppKeys()
            recentAppKeys.value = recent
            val calendarState = loadCalendarState(calendarRepository)
            _uiState.update { state ->
                state.copy(
                    snapshot = state.snapshot.copy(
                        nowMillis = clock.nowMillis(),
                        battery = batteryStatusProvider.readBatteryInfo(),
                        calendar = calendarState,
                        photoUris = photos,
                    ),
                )
            }
        }
        viewModelScope.launch {
            weatherRepository.state.collect { weather ->
                _uiState.update { state ->
                    state.copy(snapshot = state.snapshot.copy(weather = weather))
                }
            }
        }
        viewModelScope.launch {
            combine(
                appRepository.observeApps().distinctUntilChanged(),
                recentAppKeys,
            ) { apps, recent ->
                computeSuggestedApps(
                    sortedApps = apps,
                    recentKeys = recent,
                    limit = SUGGESTED_APP_LIMIT,
                    excludeSettings = false,
                )
            }.collect { suggested ->
                _uiState.update { state ->
                    state.copy(snapshot = state.snapshot.copy(suggestedApps = suggested))
                }
            }
        }
    }
}

private const val CALENDAR_WINDOW_MILLIS = 7L * 24L * 60L * 60L * 1000L
private const val CALENDAR_EVENT_LIMIT = 8
internal const val SUGGESTED_APP_LIMIT = 8

internal suspend fun loadCalendarState(calendarRepository: CalendarRepository): CalendarState {
    if (!calendarRepository.hasPermission()) return CalendarState(hasPermission = false)
    val events = calendarRepository.upcomingEvents(
        limit = CALENDAR_EVENT_LIMIT,
        windowMillis = CALENDAR_WINDOW_MILLIS,
    ).getOrDefault(emptyList())
    return CalendarState(hasPermission = true, events = events)
}
