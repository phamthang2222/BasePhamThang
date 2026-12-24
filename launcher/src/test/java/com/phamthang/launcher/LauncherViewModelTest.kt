package com.phamthang.launcher

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.phamthang.launcher.domain.logic.HomeLayoutReducer
import com.phamthang.launcher.domain.model.app.AppUsage
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.calendar.CalendarEvent
import com.phamthang.launcher.domain.model.calendar.CalendarState
import com.phamthang.launcher.domain.model.home.DropTarget
import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.domain.model.home.PageTransition
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.model.wallpaper.WallpaperPresets
import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.domain.model.weather.WeatherState
import com.phamthang.launcher.domain.usecase.AppActionsUseCase
import com.phamthang.launcher.domain.usecase.HomeSnapshot
import com.phamthang.launcher.domain.usecase.LauncherAppearanceUseCase
import com.phamthang.launcher.domain.usecase.ManageWidgetsUseCase
import com.phamthang.launcher.domain.usecase.ObserveHomeSnapshotUseCase
import com.phamthang.launcher.domain.usecase.ResolveWidgetThemesUseCase
import com.phamthang.launcher.domain.usecase.ResolvedWidgetTheme
import com.phamthang.launcher.domain.usecase.SyncHomeLayoutUseCase
import com.phamthang.launcher.presentation.home.LauncherViewModel
import com.phamthang.launcher.presentation.home.state.LauncherEvent
import com.phamthang.launcher.presentation.home.state.LauncherUiState
import com.phamthang.launcher.presentation.home.state.PlaceSearchState
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifyOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** Unit tests cho [LauncherViewModel] theo 7 nhóm kịch bản trong `P3.7`. */
@OptIn(ExperimentalCoroutinesApi::class)
class LauncherViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var observeHomeSnapshot: ObserveHomeSnapshotUseCase
    private lateinit var resolveWidgetThemes: ResolveWidgetThemesUseCase
    private lateinit var syncHomeLayout: SyncHomeLayoutUseCase
    private lateinit var manageWidgets: ManageWidgetsUseCase
    private lateinit var appActions: AppActionsUseCase
    private lateinit var appearance: LauncherAppearanceUseCase

    private lateinit var snapshotFlow: MutableSharedFlow<HomeSnapshot>
    private lateinit var weatherFlow: MutableStateFlow<WeatherState>
    private lateinit var widgetThemesFlow: MutableStateFlow<Map<String, ResolvedWidgetTheme>>
    private lateinit var layoutRevisionFlow: MutableSharedFlow<Unit>

    private val appA = app("com.a/Main", "Alpha")
    private val appB = app("com.b/Main", "Beta")
    private val appC = app("com.c/Main", "Gamma")
    private val appD = app("com.d/Main", "Delta")
    private val appE = app("com.e/Main", "Epsilon")
    private val defaultApps = listOf(appA, appB)

    private val defaultLayout = HomeLayout(
        pages = listOf(listOf(GridItem(appA.key, 0, 0))),
        dock = listOf(appB.key),
    )

    @Before
    fun setUp() {
        observeHomeSnapshot = mockk()
        resolveWidgetThemes = mockk()
        syncHomeLayout = mockk()
        manageWidgets = mockk()
        appActions = mockk()
        appearance = mockk()

        snapshotFlow = MutableSharedFlow(replay = 1)
        weatherFlow = MutableStateFlow(WeatherState())
        widgetThemesFlow = MutableStateFlow(emptyMap())
        layoutRevisionFlow = MutableSharedFlow(extraBufferCapacity = 1)

        every { observeHomeSnapshot() } returns snapshotFlow
        every { resolveWidgetThemes() } returns widgetThemesFlow
        every { manageWidgets.weatherState } returns weatherFlow
        every { syncHomeLayout.layoutRevision } returns layoutRevisionFlow

        every { syncHomeLayout.arrange(any(), any()) } answers {
            val layout = firstArg<HomeLayout>()
            val autoArrange = secondArg<Boolean>()
            if (autoArrange) HomeLayoutReducer.autoArrange(layout) else layout
        }
        every { syncHomeLayout.sync(any(), any(), any()) } answers {
            val layout = firstArg<HomeLayout>()
            val apps = secondArg<List<LauncherApp>>()
            val autoArrange = thirdArg<Boolean>()
            val reconciled = HomeLayoutReducer.reconcile(layout, apps.map { it.key })
            if (autoArrange) HomeLayoutReducer.autoArrange(reconciled) else reconciled
        }
        every { syncHomeLayout.changeGrid(any(), any(), any()) } answers {
            val layout = firstArg<HomeLayout>()
            val grid = secondArg<GridSize>()
            val autoArrange = thirdArg<Boolean>()
            val resized = HomeLayoutReducer.changeGrid(layout, grid)
            if (autoArrange) HomeLayoutReducer.autoArrange(resized) else resized
        }
        coEvery { syncHomeLayout.loadInitial(any(), any(), any()) } returns defaultLayout
        coEvery { syncHomeLayout.reloadFromExternalChange(any(), any()) } returns null
        coEvery { syncHomeLayout.save(any()) } returns Result.success(Unit)

        every { manageWidgets.hasWidget(any(), any()) } answers {
            val layout = firstArg<HomeLayout>()
            val kind = secondArg<WidgetKind>()
            layout.pages.any { page -> page.any { HomeWidget.parse(it.key)?.kind == kind } }
        }
        coEvery { manageWidgets.refreshWeather(any()) } returns Result.success(Unit)
        coEvery { manageWidgets.refreshCalendar(any(), any()) } returns CalendarState()
        coJustRun { manageWidgets.removePhoto(any()) }
        coEvery { manageWidgets.removePhotos(any()) } returns emptySet()
        coEvery { manageWidgets.setWidgetPhoto(any(), any()) } returns "/files/photo.jpg"
        coEvery { manageWidgets.setWeatherPlace(any()) } returns Result.success(Unit)
        coEvery { manageWidgets.searchWeatherPlaces(any()) } returns Result.success(emptyList())

        coEvery { appActions.hideApp(any()) } returns Result.success(Unit)
        coEvery { appActions.markAppLaunched(any()) } returns Result.success(Unit)
        coJustRun { appActions.recordAppLaunch(any()) }
        coEvery { appActions.refreshBadgeAccessStatus() } returns true

        coEvery { appearance.setPageTransition(any()) } returns Result.success(Unit)
        coEvery { appearance.applyWallpaperPreset(any(), any(), any()) } returns Result.success(Unit)
        coEvery { appearance.applyWallpaperImage(any(), any(), any()) } returns Result.success(Unit)
    }

    // region State init & hydrate

    @Test
    fun init_startsLoading_andIgnoresMutationsBeforeFirstSnapshot() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = createViewModel()
        runCurrent()

        assertEquals(LauncherUiState.Loading, vm.uiState.value)
        assertNull(vm.moveItem(appA.key, DropTarget.Page(0, 1, 0)))
        vm.changeGrid(GridSize(5, 6))
        vm.addWidget(WidgetKind.WEATHER, WidgetSize.MEDIUM, 0)
        runCurrent()

        coVerify(exactly = 0) { syncHomeLayout.loadInitial(any(), any(), any()) }
        coVerify(exactly = 0) { syncHomeLayout.save(any()) }
    }

    @Test
    fun init_firstSnapshotWithWeatherAndCalendar_hydratesSavesAndRefreshesWidgets() =
        runTest(mainDispatcherRule.testDispatcher) {
            val weatherKey = HomeWidget.createKey(WidgetKind.WEATHER, "w1")
            val calendarKey = HomeWidget.createKey(WidgetKind.CALENDAR, "c1")
            val photoKey = HomeWidget.createKey(WidgetKind.PHOTO, "p1")
            val initialLayout = HomeLayout(
                pages = listOf(
                    listOf(
                        GridItem(weatherKey, 0, 0, 4, 2),
                        GridItem(calendarKey, 0, 2, 2, 2),
                        GridItem(photoKey, 2, 2, 2, 2),
                        GridItem(appA.key, 0, 4),
                    ),
                ),
                dock = listOf(appB.key),
            )
            val expectedCalendar = CalendarState(
                hasPermission = true,
                events = listOf(CalendarEvent(1L, "Standup", 1_000L, 2_000L, allDay = false, color = 0xFF00AAFF.toInt())),
            )
            val photoUris = mapOf(photoKey to "/data/photos/p1.jpg")
            val snapshot = snapshot(
                apps = defaultApps,
                photoUris = photoUris,
                suggestedApps = listOf(appB, appA),
            )
            coEvery { syncHomeLayout.loadInitial(snapshot.sortedApps, snapshot.settings.grid, snapshot.settings.autoArrange) } returns initialLayout
            coEvery { manageWidgets.refreshCalendar() } returns expectedCalendar

            val vm = createViewModel()
            snapshotFlow.emit(snapshot)
            runCurrent()

            val ready = vm.requireReady()
            assertEquals(snapshot.appsByKey, ready.apps)
            assertEquals(defaultApps, ready.sortedApps)
            assertEquals(initialLayout, ready.layout)
            assertEquals(photoUris, ready.widgetPhotoUris)
            assertEquals(listOf(appB, appA), ready.suggestedApps)
            assertEquals(expectedCalendar, ready.calendar)
            coVerify(exactly = 1) {
                syncHomeLayout.loadInitial(defaultApps, snapshot.settings.grid, snapshot.settings.autoArrange)
            }
            coVerify(exactly = 1) { syncHomeLayout.save(initialLayout) }
            coVerify(exactly = 1) { manageWidgets.refreshWeather(false) }
            coVerify(exactly = 1) { manageWidgets.refreshCalendar() }
        }

    @Test
    fun init_firstSnapshotWithoutWeatherOrCalendar_doesNotRefreshWidgetData() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = defaultApps))

            coVerify(exactly = 1) { syncHomeLayout.loadInitial(defaultApps, GridSize.DEFAULT, false) }
            coVerify(exactly = 1) { syncHomeLayout.save(defaultLayout) }
            coVerify(exactly = 0) { manageWidgets.refreshWeather(any()) }
            coVerify(exactly = 0) { manageWidgets.refreshCalendar(any(), any()) }
        }

    // endregion

    // region Hidden apps & hideApp failure

    @Test
    fun hiddenApps_excludedBySnapshot_disappearFromSortedAppsLayoutAndSearch() =
        runTest(mainDispatcherRule.testDispatcher) {
            val layout = HomeLayout(
                pages = listOf(listOf(GridItem(appA.key, 0, 0), GridItem(appB.key, 1, 0))),
            )
            coEvery { syncHomeLayout.loadInitial(any(), any(), any()) } returns layout

            val vm = createViewModel()
            hydrate(vm, snapshot(apps = listOf(appA, appB)))
            assertEquals(listOf(appB), vm.searchApps("bet"))

            snapshotFlow.emit(snapshot(apps = listOf(appA)))
            runCurrent()

            val ready = vm.requireReady()
            assertEquals(listOf(appA), ready.sortedApps)
            assertTrue(vm.searchApps("bet").isEmpty())
            assertFalse(ready.layout.isOnHome(appB.key))
        }

    @Test
    fun hideApp_whenFailure_emitsHideFailedMessage() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { appActions.hideApp(appA.key) } returns Result.failure(IOException("disk error"))
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = defaultApps))

        vm.events.test {
            vm.hideApp(appA.key)
            runCurrent()

            assertEquals(LauncherEvent.ShowMessage(R.string.launcher_hide_failed), awaitItem())
            expectNoEvents()
        }
    }

    // endregion

    // region Edit mode & Select mode

    @Test
    fun editModeAndSelectMode_enforceDockRulesAndResetStateCleanly() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = defaultApps))

            // toggleSelected ngoài select mode phải bị bỏ qua.
            vm.toggleSelected(appA.key)
            assertTrue(vm.requireReady().selectedKeys.isEmpty())

            // Vào select mode bằng app trên Dock thì không chọn được app Dock.
            vm.enterSelectMode(appB.key)
            var ready = vm.requireReady()
            assertTrue(ready.isSelectMode)
            assertFalse(ready.isEditMode)
            assertTrue(ready.selectedKeys.isEmpty())

            // Chọn app trên trang Home và toggle trên trang Home vs Dock.
            vm.enterSelectMode(appA.key)
            ready = vm.requireReady()
            assertEquals(setOf(appA.key), ready.selectedKeys)

            vm.toggleSelected(appB.key)
            assertEquals(setOf(appA.key), vm.requireReady().selectedKeys)

            vm.toggleSelected(appA.key)
            assertTrue(vm.requireReady().selectedKeys.isEmpty())

            vm.toggleSelected(appA.key)
            assertEquals(setOf(appA.key), vm.requireReady().selectedKeys)

            // enterEditMode phải tắt select mode và xoá danh sách đang chọn.
            vm.enterEditMode()
            ready = vm.requireReady()
            assertTrue(ready.isEditMode)
            assertFalse(ready.isSelectMode)
            assertTrue(ready.selectedKeys.isEmpty())

            // exitSelectMode đặt lại cờ select mode và selectedKeys.
            vm.enterSelectMode(appA.key)
            vm.exitSelectMode()
            ready = vm.requireReady()
            assertFalse(ready.isSelectMode)
            assertTrue(ready.selectedKeys.isEmpty())

            vm.enterEditMode()
            vm.exitEditMode()
            assertFalse(vm.requireReady().isEditMode)
        }

    // endregion

    // region moveItem & Dock full & saveJob cancel

    @Test
    fun moveItem_ontoFullDock_returnsNullAndEmitsDockFull() = runTest(mainDispatcherRule.testDispatcher) {
        val fullDockLayout = HomeLayout(
            pages = listOf(listOf(GridItem(appA.key, 0, 0))),
            dock = listOf(appB.key, appC.key, appD.key, appE.key),
        )
        coEvery { syncHomeLayout.loadInitial(any(), any(), any()) } returns fullDockLayout
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = listOf(appA, appB, appC, appD, appE)))

        vm.events.test {
            val result = vm.moveItem(appA.key, DropTarget.Dock(1))
            runCurrent()

            assertNull(result)
            assertEquals(fullDockLayout, vm.requireReady().layout)
            assertEquals(LauncherEvent.ShowMessage(R.string.launcher_dock_full), awaitItem())
            expectNoEvents()
        }
        // Chỉ gọi save một lần duy nhất lúc hydrate.
        coVerify(exactly = 1) { syncHomeLayout.save(any()) }
    }

    @Test
    fun moveItem_validTarget_updatesLayoutAndSaves() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = defaultApps))

        val moved = checkNotNull(vm.moveItem(appA.key, DropTarget.Page(0, 2, 3)))
        runCurrent()

        assertEquals(GridItem(appA.key, 2, 3), vm.requireReady().layout.findItem(appA.key))
        coVerify(exactly = 1) { syncHomeLayout.save(moved) }
    }

    @Test
    fun moveItem_backToBack_cancelsPreviousSuspendedSaveJob() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = defaultApps))

        var saveAttempts = 0
        var firstSaveCancelled = false
        var lastSavedLayout: HomeLayout? = null
        coEvery { syncHomeLayout.save(any()) } coAnswers {
            val layoutArg = firstArg<HomeLayout>()
            saveAttempts++
            if (saveAttempts == 1) {
                try {
                    awaitCancellation()
                } catch (e: CancellationException) {
                    firstSaveCancelled = true
                    throw e
                }
            } else {
                lastSavedLayout = layoutArg
                Result.success(Unit)
            }
        }

        vm.events.test {
            val movedFirst = vm.moveItem(appA.key, DropTarget.Page(0, 1, 0))
            runCurrent()
            assertNotNull(movedFirst)
            assertEquals(1, saveAttempts)

            val movedSecond = vm.moveItem(appA.key, DropTarget.Page(0, 2, 1))
            runCurrent()
            assertNotNull(movedSecond)

            assertTrue(firstSaveCancelled)
            assertEquals(2, saveAttempts)
            assertEquals(movedSecond, lastSavedLayout)
            expectNoEvents()
        }
    }

    @Test
    fun moveItem_whenSaveFails_emitsSaveFailedMessage() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = defaultApps))
        coEvery { syncHomeLayout.save(any()) } returns Result.failure(IOException("write failed"))

        vm.events.test {
            vm.moveItem(appA.key, DropTarget.Page(0, 1, 2))
            runCurrent()

            assertEquals(LauncherEvent.ShowMessage(R.string.launcher_save_failed), awaitItem())
            expectNoEvents()
        }
    }

    // endregion

    // region Widget add / remove / photo cleanup

    @Test
    fun addWidget_weather_assignsWidgetBeforeSavingAndRefreshesWeather() =
        runTest(mainDispatcherRule.testDispatcher) {
            val weatherKey = HomeWidget.createKey(WidgetKind.WEATHER, "w1234567")
            coEvery { manageWidgets.addWidget(WidgetKind.WEATHER) } returns weatherKey
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = defaultApps))

            vm.addWidget(WidgetKind.WEATHER, WidgetSize.MEDIUM, page = 0)
            runCurrent()

            assertNotNull(vm.requireReady().layout.findItem(weatherKey))
            coVerifyOrder {
                manageWidgets.addWidget(WidgetKind.WEATHER)
                syncHomeLayout.save(match { it.findItem(weatherKey) != null })
            }
            coVerify(exactly = 1) { manageWidgets.refreshWeather(false) }
        }

    @Test
    fun addWidget_calendar_assignsWidgetBeforeSavingAndRefreshesCalendar() =
        runTest(mainDispatcherRule.testDispatcher) {
            val calendarKey = HomeWidget.createKey(WidgetKind.CALENDAR, "c1234567")
            val calendarState = CalendarState(
                hasPermission = true,
                events = listOf(CalendarEvent(7L, "Demo", 10L, 20L, allDay = false, color = 0)),
            )
            coEvery { manageWidgets.addWidget(WidgetKind.CALENDAR) } returns calendarKey
            coEvery { manageWidgets.refreshCalendar() } returns calendarState
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = defaultApps))

            vm.addWidget(WidgetKind.CALENDAR, WidgetSize.SMALL, page = 0)
            runCurrent()

            assertNotNull(vm.requireReady().layout.findItem(calendarKey))
            assertEquals(calendarState, vm.requireReady().calendar)
            coVerifyOrder {
                manageWidgets.addWidget(WidgetKind.CALENDAR)
                syncHomeLayout.save(match { it.findItem(calendarKey) != null })
            }
            coVerify(exactly = 1) { manageWidgets.refreshCalendar() }
        }

    @Test
    fun removeWidget_deletesPhotoOnlyForPhotoWidgets() = runTest(mainDispatcherRule.testDispatcher) {
        val photoKey = HomeWidget.createKey(WidgetKind.PHOTO, "p1")
        val clockKey = HomeWidget.createKey(WidgetKind.CLOCK, "c1")
        val layout = HomeLayout(
            pages = listOf(
                listOf(
                    GridItem(photoKey, 0, 0, 2, 2),
                    GridItem(clockKey, 2, 0, 2, 2),
                    GridItem(appA.key, 0, 2),
                ),
            ),
        )
        coEvery { syncHomeLayout.loadInitial(any(), any(), any()) } returns layout
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = listOf(appA)))

        vm.removeWidget(clockKey)
        runCurrent()
        assertNull(vm.requireReady().layout.findItem(clockKey))
        coVerify(exactly = 0) { manageWidgets.removePhoto(any()) }

        vm.removeWidget(photoKey)
        runCurrent()
        assertNull(vm.requireReady().layout.findItem(photoKey))
        coVerify(exactly = 1) { manageWidgets.removePhoto(photoKey) }
    }

    @Test
    fun removeFromHome_withPhotoWidget_callsRemovePhotosAndKeepsAppInLibraryOnly() =
        runTest(mainDispatcherRule.testDispatcher) {
            val photoKey = HomeWidget.createKey(WidgetKind.PHOTO, "p1")
            val layout = HomeLayout(
                pages = listOf(listOf(GridItem(photoKey, 0, 0, 2, 2), GridItem(appA.key, 2, 0))),
            )
            val keysToRemove = setOf(photoKey, appA.key)
            coEvery { syncHomeLayout.loadInitial(any(), any(), any()) } returns layout
            coEvery { manageWidgets.removePhotos(keysToRemove) } returns setOf(photoKey)
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = listOf(appA)))

            vm.removeFromHome(keysToRemove)
            runCurrent()

            val ready = vm.requireReady()
            assertNull(ready.layout.findItem(photoKey))
            assertNull(ready.layout.findItem(appA.key))
            assertTrue(appA.key in ready.layout.libraryOnly)
            coVerify(exactly = 1) { manageWidgets.removePhotos(keysToRemove) }
        }

    @Test
    fun setWidgetPhoto_delegatesUriToManageWidgets() = runTest(mainDispatcherRule.testDispatcher) {
        val photoKey = HomeWidget.createKey(WidgetKind.PHOTO, "p1")
        val uri = mockk<Uri>()
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = defaultApps))

        vm.setWidgetPhoto(photoKey, uri)
        runCurrent()

        coVerify(exactly = 1) { manageWidgets.setWidgetPhoto(photoKey, uri) }
    }

    // endregion

    // region Weather place search debounce & cancellation

    @Test
    fun searchWeatherPlaces_queryShorterThanTwoChars_doesNotCallUseCase() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = defaultApps))

            vm.searchWeatherPlaces(" h ")
            advanceTimeBy(1_000L)
            runCurrent()

            val search = vm.requireReady().placeSearch
            assertEquals("h", search.query)
            assertFalse(search.isLoading)
            assertFalse(search.failed)
            assertTrue(search.results.isEmpty())
            coVerify(exactly = 0) { manageWidgets.searchWeatherPlaces(any()) }
        }

    @Test
    fun searchWeatherPlaces_rapidTyping_debouncesToLatestQueryAfter350Ms() =
        runTest(mainDispatcherRule.testDispatcher) {
            val hanoi = WeatherPlace("Hanoi", 21.0285, 105.8542, "Vietnam")
            coEvery { manageWidgets.searchWeatherPlaces("hanoi") } returns Result.success(listOf(hanoi))
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = defaultApps))

            vm.searchWeatherPlaces("ha")
            runCurrent()
            assertEquals("ha", vm.requireReady().placeSearch.query)
            assertTrue(vm.requireReady().placeSearch.isLoading)

            advanceTimeBy(100L)
            runCurrent()
            coVerify(exactly = 0) { manageWidgets.searchWeatherPlaces(any()) }

            vm.searchWeatherPlaces("hanoi")
            runCurrent()
            assertEquals("hanoi", vm.requireReady().placeSearch.query)
            assertTrue(vm.requireReady().placeSearch.isLoading)

            advanceTimeBy(349L)
            runCurrent()
            coVerify(exactly = 0) { manageWidgets.searchWeatherPlaces(any()) }

            advanceTimeBy(1L)
            runCurrent()
            coVerify(exactly = 1) { manageWidgets.searchWeatherPlaces("hanoi") }
            coVerify(exactly = 0) { manageWidgets.searchWeatherPlaces("ha") }
            assertEquals(PlaceSearchState(query = "hanoi", results = listOf(hanoi)), vm.requireReady().placeSearch)
        }

    @Test
    fun clearPlaceSearch_cancelsPendingSearchAndResetsState() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = defaultApps))

            vm.searchWeatherPlaces("hanoi")
            advanceTimeBy(200L)
            runCurrent()

            vm.clearPlaceSearch()
            advanceTimeBy(500L)
            runCurrent()

            assertEquals(PlaceSearchState(), vm.requireReady().placeSearch)
            coVerify(exactly = 0) { manageWidgets.searchWeatherPlaces(any()) }
        }

    @Test
    fun searchWeatherPlaces_whenFailure_setsFailedTrue() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { manageWidgets.searchWeatherPlaces("nowhere") } returns Result.failure(IOException("offline"))
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = defaultApps))

        vm.searchWeatherPlaces("nowhere")
        advanceTimeBy(350L)
        runCurrent()

        assertEquals(
            PlaceSearchState(query = "nowhere", isLoading = false, results = emptyList(), failed = true),
            vm.requireReady().placeSearch,
        )
    }

    // endregion

    // region Settings/Grid change, setPageTransition, lastHomePage, badge access & wallpaper

    @Test
    fun snapshotSettingsChange_gridAndAutoArrange_relayoutsAndSaves() =
        runTest(mainDispatcherRule.testDispatcher) {
            val sparseLayout = HomeLayout(
                grid = GridSize.DEFAULT,
                pages = listOf(listOf(GridItem(appA.key, 0, 0), GridItem(appB.key, 3, 5))),
            )
            coEvery { syncHomeLayout.loadInitial(any(), any(), any()) } returns sparseLayout
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = defaultApps))

            val nextSettings = LauncherSettings(grid = GridSize(5, 6), autoArrange = true)
            snapshotFlow.emit(snapshot(apps = defaultApps, settings = nextSettings))
            runCurrent()

            val ready = vm.requireReady()
            assertEquals(GridSize(5, 6), ready.layout.grid)
            assertEquals(GridItem(appB.key, 1, 0), ready.layout.findItem(appB.key))
            coVerify(exactly = 1) { syncHomeLayout.changeGrid(sparseLayout, GridSize(5, 6), true) }
            coVerify(exactly = 1) { syncHomeLayout.save(ready.layout) }
        }

    @Test
    fun snapshotAppsAndGridChange_resizesBeforeSyncingAndSaves() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = defaultApps))

            val nextApps = listOf(appA, appB, appC)
            val nextSettings = LauncherSettings(grid = GridSize(5, 6), autoArrange = true)
            snapshotFlow.emit(snapshot(apps = nextApps, settings = nextSettings))
            runCurrent()

            val ready = vm.requireReady()
            assertEquals(GridSize(5, 6), ready.layout.grid)
            assertTrue(ready.layout.isOnHome(appC.key))
            verifyOrder {
                syncHomeLayout.changeGrid(defaultLayout, GridSize(5, 6), false)
                syncHomeLayout.sync(any(), nextApps, true)
            }
            coVerify(exactly = 1) { syncHomeLayout.save(ready.layout) }
        }

    @Test
    fun setPageTransition_noOpsWhenUnchanged_andEmitsSaveFailedOnFailure() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { appearance.setPageTransition(PageTransition.FLIP) } returns
                Result.failure(IOException("prefs failed"))
            val vm = createViewModel()
            hydrate(vm, snapshot(apps = defaultApps, settings = LauncherSettings(transition = PageTransition.DEFAULT)))

            vm.setPageTransition(PageTransition.DEFAULT)
            runCurrent()
            coVerify(exactly = 0) { appearance.setPageTransition(any()) }

            vm.events.test {
                vm.setPageTransition(PageTransition.FLIP)
                runCurrent()

                assertEquals(LauncherEvent.ShowMessage(R.string.launcher_save_failed), awaitItem())
                expectNoEvents()
            }
            coVerify(exactly = 1) { appearance.setPageTransition(PageTransition.FLIP) }
        }

    @Test
    fun onHomePageSelected_updatesStateAndSavedStateHandle_andRestoresOnHydrate() =
        runTest(mainDispatcherRule.testDispatcher) {
            val savedStateHandle = SavedStateHandle(mapOf(KEY_LAST_HOME_PAGE to 3))
            val vm = createViewModel(savedStateHandle)
            hydrate(vm, snapshot(apps = defaultApps))
            assertEquals(3, vm.requireReady().lastHomePage)

            vm.onHomePageSelected(2)
            assertEquals(2, vm.requireReady().lastHomePage)
            assertEquals(2, savedStateHandle.get<Int>(KEY_LAST_HOME_PAGE))
        }

    @Test
    fun refreshBadgeAccessStatus_delegatesToAppActions() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = defaultApps))

        vm.refreshBadgeAccessStatus()
        runCurrent()

        coVerify(exactly = 1) { appActions.refreshBadgeAccessStatus() }
    }

    @Test
    fun applyWallpaperAndWeatherPlace_emitExpectedEvents() = runTest(mainDispatcherRule.testDispatcher) {
        val uri = mockk<Uri>()
        val preset = WallpaperPresets.ALL.first()
        coEvery { appearance.applyWallpaperImage(uri, 1080, 2400) } returns Result.success(Unit)
        coEvery { appearance.applyWallpaperPreset(preset, 1080, 2400) } returns Result.failure(IOException("io"))
        coEvery { manageWidgets.setWeatherPlace(any()) } returns Result.failure(IOException("net"))
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = defaultApps))

        vm.events.test {
            vm.applyWallpaperImage(uri, 1080, 2400)
            runCurrent()
            assertEquals(LauncherEvent.WallpaperChanged, awaitItem())

            vm.applyWallpaperPreset(preset, 1080, 2400)
            runCurrent()
            assertEquals(LauncherEvent.ShowMessage(R.string.launcher_wallpaper_failed), awaitItem())

            vm.setWeatherPlace(WeatherPlace("Tokyo", 35.6762, 139.6503))
            runCurrent()
            assertEquals(LauncherEvent.ShowMessage(R.string.launcher_weather_failed), awaitItem())

            expectNoEvents()
        }
    }

    @Test
    fun layoutRevision_reloadsExternalLayoutWithoutSaving() = runTest(mainDispatcherRule.testDispatcher) {
        val weatherKey = HomeWidget.createKey(WidgetKind.WEATHER, "ext1")
        val externalLayout = HomeLayout(
            pages = listOf(listOf(GridItem(appA.key, 0, 0), GridItem(weatherKey, 0, 1, 4, 2))),
            dock = listOf(appB.key),
        )
        coEvery { syncHomeLayout.reloadFromExternalChange(defaultApps, false) } returns externalLayout
        val vm = createViewModel()
        hydrate(vm, snapshot(apps = defaultApps))

        layoutRevisionFlow.emit(Unit)
        runCurrent()

        assertEquals(externalLayout, vm.requireReady().layout)
        coVerify(exactly = 1) { syncHomeLayout.reloadFromExternalChange(defaultApps, false) }
        // Chỉ lưu đúng 1 lần lúc hydrate, không lưu lại khi reload từ thay đổi bên ngoài.
        coVerify(exactly = 1) { syncHomeLayout.save(any()) }
        coVerify(exactly = 1) { manageWidgets.refreshWeather(false) }
    }

    // endregion

    private fun createViewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()): LauncherViewModel =
        LauncherViewModel(
            savedStateHandle = savedStateHandle,
            observeHomeSnapshot = observeHomeSnapshot,
            resolveWidgetThemes = resolveWidgetThemes,
            syncHomeLayout = syncHomeLayout,
            manageWidgets = manageWidgets,
            appActions = appActions,
            appearance = appearance,
        )

    private suspend fun TestScope.hydrate(vm: LauncherViewModel, snapshot: HomeSnapshot) {
        snapshotFlow.emit(snapshot)
        runCurrent()
        assertTrue(vm.uiState.value is LauncherUiState.Ready)
    }

    private fun LauncherViewModel.requireReady(): LauncherUiState.Ready =
        uiState.value as LauncherUiState.Ready

    private fun snapshot(
        apps: List<LauncherApp>,
        settings: LauncherSettings = LauncherSettings(),
        usage: AppUsage = AppUsage(),
        libraryConfig: AppLibraryConfig = AppLibraryConfig(),
        badgeCounts: Map<String, Int> = emptyMap(),
        recentAppKeys: List<String> = emptyList(),
        photoUris: Map<String, String> = emptyMap(),
        newAppKeys: Set<String> = emptySet(),
        suggestedApps: List<LauncherApp> = emptyList(),
    ): HomeSnapshot = HomeSnapshot(
        sortedApps = apps,
        appsByKey = apps.associateBy { it.key },
        settings = settings,
        usage = usage,
        libraryConfig = libraryConfig,
        badgeCounts = badgeCounts,
        recentAppKeys = recentAppKeys,
        photoUris = photoUris,
        newAppKeys = newAppKeys,
        suggestedApps = suggestedApps,
    )

    private fun app(key: String, label: String): LauncherApp {
        val pkg = key.substringBefore('/')
        val activity = key.substringAfter('/')
        return LauncherApp(key = key, packageName = pkg, activityName = activity, label = label, category = -1)
    }

    private companion object {
        const val KEY_LAST_HOME_PAGE = "last_home_page"
    }
}
