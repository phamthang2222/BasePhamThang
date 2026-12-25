package com.phamthang.base.ui.feature.add_widget

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.base.R
import com.phamthang.base.domain.repository.BatteryStatusProvider
import com.phamthang.launcher.common.Clock
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.calendar.CalendarEvent
import com.phamthang.launcher.domain.model.calendar.CalendarState
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.weather.WeatherState
import com.phamthang.launcher.domain.model.weather.WeatherStatus
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.CalendarRepository
import com.phamthang.launcher.domain.repository.HomeLayoutRepository
import com.phamthang.launcher.domain.repository.WeatherRepository
import com.phamthang.launcher.domain.repository.WidgetPrefsRepository
import com.phamthang.launcher.domain.usecase.ComputeSuggestedAppsUseCase
import com.phamthang.launcher.presentation.home.homewidget.BatteryInfo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddWidgetDetailVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val homeLayoutRepository: HomeLayoutRepository = mockk()
    private val appRepository: AppRepository = mockk()
    private val weatherRepository: WeatherRepository = mockk()
    private val calendarRepository: CalendarRepository = mockk()
    private val widgetPrefsRepository: WidgetPrefsRepository = mockk()
    private val batteryStatusProvider: BatteryStatusProvider = mockk()
    private val clock: Clock = mockk()

    private val appsFlow = MutableStateFlow<List<LauncherApp>>(emptyList())
    private val weatherFlow = MutableStateFlow(WeatherState(status = WeatherStatus.LOADING))

    private fun createViewModel(kindId: String?, targetPage: Int = 2): AddWidgetDetailVM {
        every { appRepository.observeApps() } returns appsFlow
        every { weatherRepository.state } returns weatherFlow
        val handle = SavedStateHandle(
            buildMap {
                put(AddWidgetActivity.EXTRA_TARGET_PAGE, targetPage)
                if (kindId != null) put(AddWidgetDetailActivity.EXTRA_WIDGET_KIND, kindId)
            },
        )
        return AddWidgetDetailVM(
            savedStateHandle = handle,
            homeLayoutRepository = homeLayoutRepository,
            appRepository = appRepository,
            weatherRepository = weatherRepository,
            calendarRepository = calendarRepository,
            widgetPrefsRepository = widgetPrefsRepository,
            computeSuggestedApps = ComputeSuggestedAppsUseCase(),
            batteryStatusProvider = batteryStatusProvider,
            clock = clock,
            ioDispatcher = mainDispatcherRule.dispatcher,
        )
    }

    @Test
    fun invalidWidgetKind_emitsErrorAndSkipsLoading() = runTest {
        val vm = createViewModel(kindId = "unknown_kind")
        advanceUntilIdle()

        assertEquals(AddWidgetDetailUiState.Error, vm.uiState.value)
        coVerify(exactly = 0) { widgetPrefsRepository.getPhotoUris() }
        coVerify(exactly = 0) { widgetPrefsRepository.getRecentAppKeys() }
    }

    @Test
    fun validKind_loadsInjectedClockBatteryCalendarPhotosAndSuggestedApps() = runTest {
        val appSettings = LauncherApp(
            key = LauncherApp.settingsKey("com.phamthang.base"),
            packageName = "com.phamthang.base",
            activityName = LauncherApp.SETTINGS_ACTIVITY_NAME,
            label = "Settings",
            category = -1,
        )
        val appA = LauncherApp("com.a/Main", "com.a", "Main", "Alpha", 0)
        val appB = LauncherApp("com.b/Main", "com.b", "Main", "Beta", 0)
        val event = CalendarEvent(1L, "Standup", 1000L, 2000L, allDay = false, color = 0xFF0000)
        val photos = mapOf("widget:photo:1" to "file:///photo.jpg")
        val initialBattery = BatteryInfo(level = 70, charging = false)
        val refreshedBattery = BatteryInfo(level = 75, charging = true)

        every { clock.nowMillis() } returnsMany listOf(10_000L, 20_000L)
        every { batteryStatusProvider.readBatteryInfo() } returnsMany listOf(initialBattery, refreshedBattery)
        coEvery { widgetPrefsRepository.getPhotoUris() } returns photos
        coEvery { widgetPrefsRepository.getRecentAppKeys() } returns listOf(appB.key)
        every { calendarRepository.hasPermission() } returns true
        coEvery { calendarRepository.upcomingEvents(any(), any()) } returns Result.success(listOf(event))
        appsFlow.value = listOf(appSettings, appA, appB)

        val vm = createViewModel(kindId = WidgetKind.APP_SUGGESTIONS.id, targetPage = 1)
        val initial = vm.uiState.value as AddWidgetDetailUiState.Content
        assertEquals(WidgetKind.APP_SUGGESTIONS, initial.kind)
        assertEquals(WidgetKind.APP_SUGGESTIONS.supportedSizes, initial.sizes)
        assertEquals(10_000L, initial.snapshot.nowMillis)
        assertEquals(initialBattery, initial.snapshot.battery)

        advanceUntilIdle()

        val loaded = vm.uiState.value as AddWidgetDetailUiState.Content
        assertEquals(20_000L, loaded.snapshot.nowMillis)
        assertEquals(refreshedBattery, loaded.snapshot.battery)
        assertEquals(photos, loaded.snapshot.photoUris)
        assertEquals(CalendarState(hasPermission = true, events = listOf(event)), loaded.snapshot.calendar)
        assertEquals(listOf(appB, appSettings, appA), loaded.snapshot.suggestedApps)

        // Updating observed apps recomputes suggested apps reactively.
        val appC = LauncherApp("com.c/Main", "com.c", "Main", "Gamma", 0)
        appsFlow.value = listOf(appSettings, appA, appB, appC)
        weatherFlow.value = WeatherState(status = WeatherStatus.READY)
        advanceUntilIdle()

        val updated = vm.uiState.value as AddWidgetDetailUiState.Content
        assertEquals(listOf(appB, appSettings, appA, appC), updated.snapshot.suggestedApps)
        assertEquals(WeatherStatus.READY, updated.snapshot.weather.status)
    }

    @Test
    fun calendarWithoutPermission_returnsNoPermissionStateWithoutQueryingEvents() = runTest {
        every { clock.nowMillis() } returns 1L
        every { batteryStatusProvider.readBatteryInfo() } returns BatteryInfo(level = 50)
        coEvery { widgetPrefsRepository.getPhotoUris() } returns emptyMap()
        coEvery { widgetPrefsRepository.getRecentAppKeys() } returns emptyList()
        every { calendarRepository.hasPermission() } returns false

        val vm = createViewModel(kindId = WidgetKind.CALENDAR.id)
        advanceUntilIdle()

        val content = vm.uiState.value as AddWidgetDetailUiState.Content
        assertEquals(CalendarState(hasPermission = false, events = emptyList()), content.snapshot.calendar)
        coVerify(exactly = 0) { calendarRepository.upcomingEvents(any(), any()) }
    }

    @Test
    fun addWidget_successEmitsAppliedAndFinish() = runTest {
        stubIdleDefaults()
        coEvery { homeLayoutRepository.addWidget(WidgetKind.WEATHER, WidgetSize.MEDIUM, 3) } returns Result.success(Unit)

        val vm = createViewModel(kindId = WidgetKind.WEATHER.id, targetPage = 3)
        advanceUntilIdle()

        vm.events.test {
            vm.addWidget(WidgetSize.MEDIUM)
            assertTrue((vm.uiState.value as AddWidgetDetailUiState.Content).isApplying)
            advanceUntilIdle()

            assertEquals(AddWidgetDetailEvent.AppliedAndFinish, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 1) { homeLayoutRepository.addWidget(WidgetKind.WEATHER, WidgetSize.MEDIUM, 3) }
    }

    @Test
    fun addWidget_failureEmitsShowMessageAndResetsIsApplying() = runTest {
        stubIdleDefaults()
        coEvery {
            homeLayoutRepository.addWidget(WidgetKind.CLOCK, WidgetSize.SMALL, 1)
        } returns Result.failure(IllegalStateException("db"))

        val vm = createViewModel(kindId = WidgetKind.CLOCK.id, targetPage = 1)
        advanceUntilIdle()

        vm.events.test {
            vm.addWidget(WidgetSize.SMALL)
            advanceUntilIdle()

            assertEquals(AddWidgetDetailEvent.ShowMessage(R.string.add_widget_failed), awaitItem())
            assertFalse((vm.uiState.value as AddWidgetDetailUiState.Content).isApplying)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun stubIdleDefaults() {
        every { clock.nowMillis() } returns 1_000L
        every { batteryStatusProvider.readBatteryInfo() } returns BatteryInfo(level = 80)
        coEvery { widgetPrefsRepository.getPhotoUris() } returns emptyMap()
        coEvery { widgetPrefsRepository.getRecentAppKeys() } returns emptyList()
        every { calendarRepository.hasPermission() } returns false
    }
}
