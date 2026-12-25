package com.phamthang.base.ui.feature.add_widget

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.R
import com.phamthang.base.domain.repository.BatteryStatusProvider
import com.phamthang.launcher.common.Clock
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.CalendarRepository
import com.phamthang.launcher.domain.repository.HomeLayoutRepository
import com.phamthang.launcher.domain.repository.WeatherRepository
import com.phamthang.launcher.domain.repository.WidgetPrefsRepository
import com.phamthang.launcher.domain.usecase.ComputeSuggestedAppsUseCase
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AddWidgetDetailUiState {
    data object Error : AddWidgetDetailUiState
    data class Content(
        val kind: WidgetKind,
        val sizes: List<WidgetSize>,
        val snapshot: WidgetSnapshot,
        val isApplying: Boolean = false,
    ) : AddWidgetDetailUiState
}

sealed interface AddWidgetDetailEvent {
    data class ShowMessage(@StringRes val messageRes: Int) : AddWidgetDetailEvent
    data object AppliedAndFinish : AddWidgetDetailEvent
}

@HiltViewModel
class AddWidgetDetailVM @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val homeLayoutRepository: HomeLayoutRepository,
    private val appRepository: AppRepository,
    private val weatherRepository: WeatherRepository,
    private val calendarRepository: CalendarRepository,
    private val widgetPrefsRepository: WidgetPrefsRepository,
    private val computeSuggestedApps: ComputeSuggestedAppsUseCase,
    private val batteryStatusProvider: BatteryStatusProvider,
    private val clock: Clock,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val targetPage: Int = savedStateHandle.get<Int>(AddWidgetActivity.EXTRA_TARGET_PAGE) ?: 0
    private val widgetKind: WidgetKind? =
        savedStateHandle.get<String>(AddWidgetDetailActivity.EXTRA_WIDGET_KIND)?.let(WidgetKind::fromId)

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<AddWidgetDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AddWidgetDetailEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<AddWidgetDetailEvent> = _events.asSharedFlow()

    private val recentAppKeys = MutableStateFlow<List<String>>(emptyList())

    init {
        if (widgetKind != null) {
            loadSnapshotData()
        }
    }

    private fun createInitialState(): AddWidgetDetailUiState {
        val kind = widgetKind ?: return AddWidgetDetailUiState.Error
        return AddWidgetDetailUiState.Content(
            kind = kind,
            sizes = kind.supportedSizes,
            snapshot = WidgetSnapshot(
                nowMillis = clock.nowMillis(),
                battery = batteryStatusProvider.readBatteryInfo(),
                weather = weatherRepository.state.value,
            ),
        )
    }

    private fun loadSnapshotData() {
        viewModelScope.launch(ioDispatcher) {
            val photos = widgetPrefsRepository.getPhotoUris()
            val recent = widgetPrefsRepository.getRecentAppKeys()
            recentAppKeys.value = recent
            val calendarState = loadCalendarState(calendarRepository)
            updateContentSnapshot { snapshot ->
                snapshot.copy(
                    nowMillis = clock.nowMillis(),
                    battery = batteryStatusProvider.readBatteryInfo(),
                    calendar = calendarState,
                    photoUris = photos,
                )
            }
        }
        viewModelScope.launch {
            weatherRepository.state.collect { weather ->
                updateContentSnapshot { it.copy(weather = weather) }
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
                updateContentSnapshot { it.copy(suggestedApps = suggested) }
            }
        }
    }

    private inline fun updateContentSnapshot(transform: (WidgetSnapshot) -> WidgetSnapshot) {
        _uiState.update { state ->
            if (state is AddWidgetDetailUiState.Content) {
                state.copy(snapshot = transform(state.snapshot))
            } else {
                state
            }
        }
    }

    fun addWidget(selectedSize: WidgetSize) {
        val current = _uiState.value as? AddWidgetDetailUiState.Content ?: return
        if (current.isApplying) return

        _uiState.value = current.copy(isApplying = true)
        viewModelScope.launch {
            homeLayoutRepository.addWidget(
                kind = current.kind,
                size = selectedSize,
                page = targetPage,
            ).onSuccess {
                _events.tryEmit(AddWidgetDetailEvent.AppliedAndFinish)
            }.onFailure {
                _uiState.update { state ->
                    if (state is AddWidgetDetailUiState.Content) state.copy(isApplying = false) else state
                }
                _events.tryEmit(AddWidgetDetailEvent.ShowMessage(R.string.add_widget_failed))
            }
        }
    }
}
