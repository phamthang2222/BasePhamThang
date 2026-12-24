package com.phamthang.base.ui.feature.add_widget

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.domain.model.calendar.CalendarState
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.CalendarRepository
import com.phamthang.launcher.domain.repository.WeatherRepository
import com.phamthang.launcher.domain.repository.WidgetPrefsRepository
import com.phamthang.launcher.presentation.home.homewidget.BatteryInfo
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot
import com.phamthang.launcher.domain.usecase.ComputeSuggestedAppsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    @param:ApplicationContext private val context: Context,
) : ViewModel() {

    val targetPage: Int = savedStateHandle.get<Int>(AddWidgetActivity.EXTRA_TARGET_PAGE) ?: 0

    private val _uiState = MutableStateFlow(
        AddWidgetUiState(
            snapshot = WidgetSnapshot(
                nowMillis = System.currentTimeMillis(),
                battery = readBatteryInfo(context),
                weather = weatherRepository.state.value,
            ),
        ),
    )
    val uiState: StateFlow<AddWidgetUiState> = _uiState.asStateFlow()

    private var recentAppKeys: List<String> = emptyList()

    init {
        loadSnapshotData()
    }

    private fun loadSnapshotData() {
        viewModelScope.launch(Dispatchers.IO) {
            val photos = widgetPrefsRepository.getPhotoUris()
            val recent = widgetPrefsRepository.getRecentAppKeys()
            recentAppKeys = recent
            val calendarState = loadCalendarState(calendarRepository)
            _uiState.update { state ->
                state.copy(
                    snapshot = state.snapshot.copy(
                        nowMillis = System.currentTimeMillis(),
                        battery = readBatteryInfo(context),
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
            appRepository.observeApps()
                .distinctUntilChanged()
                .collect { apps ->
                    val suggested = computeSuggestedApps(
                        sortedApps = apps,
                        recentKeys = recentAppKeys,
                        limit = SUGGESTED_APP_LIMIT,
                        excludeSettings = false,
                    )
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

internal fun readBatteryInfo(context: Context): BatteryInfo {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    return BatteryInfo(level = pct, charging = charging)
}

internal suspend fun loadCalendarState(calendarRepository: CalendarRepository): CalendarState {
    if (!calendarRepository.hasPermission()) return CalendarState(hasPermission = false)
    val events = calendarRepository.upcomingEvents(
        limit = CALENDAR_EVENT_LIMIT,
        windowMillis = CALENDAR_WINDOW_MILLIS,
    ).getOrDefault(emptyList())
    return CalendarState(hasPermission = true, events = events)
}
