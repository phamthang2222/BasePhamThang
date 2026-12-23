package com.phamthang.base.ui.feature.add_widget

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.model.CalendarState
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.repository.AppRepository
import com.phamthang.launcher.repository.CalendarRepository
import com.phamthang.launcher.repository.WeatherRepository
import com.phamthang.launcher.repository.WidgetPrefsStore
import com.phamthang.launcher.ui.homewidget.BatteryInfo
import com.phamthang.launcher.ui.homewidget.WidgetSnapshot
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
    private val widgetPrefsStore: WidgetPrefsStore,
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
            val photos = widgetPrefsStore.getPhotoUris()
            val recent = widgetPrefsStore.getRecentAppKeys()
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
                    val suggested = computeSuggestedApps(apps, recentAppKeys)
                    _uiState.update { state ->
                        state.copy(snapshot = state.snapshot.copy(suggestedApps = suggested))
                    }
                }
        }
    }
}

private const val CALENDAR_WINDOW_MILLIS = 7L * 24L * 60L * 60L * 1000L
private const val CALENDAR_EVENT_LIMIT = 8
private const val SUGGESTED_APP_LIMIT = 8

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

internal fun computeSuggestedApps(
    apps: List<LauncherApp>,
    recentKeys: List<String>,
): List<LauncherApp> {
    if (apps.isEmpty()) return emptyList()
    val appsByKey = apps.associateBy { it.key }
    val result = ArrayList<LauncherApp>(SUGGESTED_APP_LIMIT)
    val seen = HashSet<String>(SUGGESTED_APP_LIMIT)
    for (key in recentKeys) {
        val app = appsByKey[key] ?: continue
        if (seen.add(key)) {
            result.add(app)
            if (result.size >= SUGGESTED_APP_LIMIT) return result
        }
    }
    for (app in apps) {
        if (seen.add(app.key)) {
            result.add(app)
            if (result.size >= SUGGESTED_APP_LIMIT) return result
        }
    }
    return result
}
