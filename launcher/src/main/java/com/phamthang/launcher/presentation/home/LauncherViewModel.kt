package com.phamthang.launcher.presentation.home

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.home.DropTarget
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.library.LibraryGroup
import com.phamthang.launcher.domain.model.home.PageTransition
import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.domain.model.weather.WeatherState
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.presentation.home.state.HomeWidgetTheme
import com.phamthang.launcher.domain.usecase.AppActionsUseCase
import com.phamthang.launcher.domain.usecase.HomeSnapshot
import com.phamthang.launcher.domain.usecase.LauncherAppearanceUseCase
import com.phamthang.launcher.domain.usecase.ManageWidgetsUseCase
import com.phamthang.launcher.domain.usecase.ObserveHomeSnapshotUseCase
import com.phamthang.launcher.domain.usecase.ResolveWidgetThemesUseCase
import com.phamthang.launcher.domain.usecase.SyncHomeLayoutUseCase
import com.phamthang.launcher.domain.logic.HomeLayoutReducer
import com.phamthang.launcher.domain.logic.LibraryGrouper
import com.phamthang.launcher.domain.model.wallpaper.WallpaperPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.phamthang.launcher.presentation.home.state.LauncherEvent
import com.phamthang.launcher.presentation.home.state.LauncherUiState
import com.phamthang.launcher.presentation.home.state.PlaceSearchState

/**
 * Giữ và thay đổi trạng thái màn Home.
 *
 * Cách tính vị trí icon nằm ở [HomeLayoutReducer] (hàm thuần, có unit test); lớp này điều phối các UseCase,
 * giữ trạng thái qua [LauncherUiState] và phát sự kiện một lần qua [events].
 */
@HiltViewModel
internal class LauncherViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val observeHomeSnapshot: ObserveHomeSnapshotUseCase,
    private val resolveWidgetThemes: ResolveWidgetThemesUseCase,
    private val syncHomeLayout: SyncHomeLayoutUseCase,
    private val manageWidgets: ManageWidgetsUseCase,
    private val appActions: AppActionsUseCase,
    private val appearance: LauncherAppearanceUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LauncherUiState>(LauncherUiState.Loading)
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<LauncherEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<LauncherEvent> = _events.asSharedFlow()

    private val homeSnapshot: StateFlow<HomeSnapshot?> = observeHomeSnapshot()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var saveJob: Job? = null
    private var placeSearchJob: Job? = null

    init {
        viewModelScope.launch {
            var lastSnapshot: HomeSnapshot? = null
            combine(
                homeSnapshot.filterNotNull(),
                manageWidgets.weatherState,
                resolveWidgetThemes().map { resolved ->
                    resolved.mapValues { (_, theme) -> HomeWidgetTheme(theme.colors, theme.backgrounds) }
                },
            ) { snapshot, weather, themes ->
                Triple(snapshot, weather, themes)
            }.collect { (snapshot, weather, themes) ->
                val previousSnapshot = lastSnapshot
                lastSnapshot = snapshot
                onHomeInputsChanged(previousSnapshot, snapshot, weather, themes)
            }
        }
        viewModelScope.launch {
            syncHomeLayout.layoutRevision.collect { reloadLayoutFromExternalChange() }
        }
    }

    /** Đọc lại bố cục khi bên ngoài (ví dụ màn Theme) thêm widget; không gọi persist() để tránh vòng lặp. */
    private suspend fun reloadLayoutFromExternalChange() {
        val current = _uiState.value as? LauncherUiState.Ready ?: return
        val next = syncHomeLayout.reloadFromExternalChange(
            apps = current.sortedApps,
            autoArrange = current.settings.autoArrange,
        ) ?: return
        val snapshot = homeSnapshot.value
        updateReady { state ->
            val nextLibrary = if (snapshot != null) computeLibraryGroups(next, snapshot) else state.libraryGroups
            state.copy(
                layout = next,
                libraryGroups = if (nextLibrary == state.libraryGroups) state.libraryGroups else nextLibrary,
            )
        }
        refreshWidgetData()
    }

    /**
     * Phản hồi khi [HomeSnapshot], thời tiết hoặc theme widget thay đổi.
     * Lần đầu thì tải bố cục đã lưu rồi chuyển [LauncherUiState.Loading] sang [LauncherUiState.Ready];
     * các lần sau chỉ đồng bộ/lưu bố cục khi danh sách app, lưới hoặc tuỳ chọn tự sắp xếp đổi.
     */
    private suspend fun onHomeInputsChanged(
        previousSnapshot: HomeSnapshot?,
        snapshot: HomeSnapshot,
        weather: WeatherState,
        themes: Map<String, HomeWidgetTheme>,
    ) {
        if (previousSnapshot == null || _uiState.value !is LauncherUiState.Ready) {
            val layout = syncHomeLayout.loadInitial(
                apps = snapshot.sortedApps,
                targetGrid = snapshot.settings.grid,
                autoArrange = snapshot.settings.autoArrange,
            )
            val initialPage = savedStateHandle.get<Int>(KEY_LAST_HOME_PAGE) ?: 0
            _uiState.value = LauncherUiState.Ready(
                apps = snapshot.appsByKey,
                sortedApps = snapshot.sortedApps,
                layout = layout,
                newAppKeys = snapshot.newAppKeys,
                badgeCounts = snapshot.badgeCounts,
                libraryGroups = computeLibraryGroups(layout, snapshot),
                settings = snapshot.settings,
                weather = weather,
                suggestedApps = snapshot.suggestedApps,
                widgetPhotoUris = snapshot.photoUris,
                widgetThemes = themes,
                lastHomePage = initialPage,
            )
            persist(layout)
            refreshWidgetData()
            return
        }

        if (previousSnapshot == snapshot) {
            updateReady { state ->
                if (state.weather == weather && state.widgetThemes == themes) {
                    state
                } else {
                    state.copy(weather = weather, widgetThemes = themes)
                }
            }
            return
        }

        val appsChanged = previousSnapshot.sortedApps != snapshot.sortedApps
        val settingsLayoutChanged =
            previousSnapshot.settings.grid != snapshot.settings.grid ||
                previousSnapshot.settings.autoArrange != snapshot.settings.autoArrange
        var layoutToPersist: HomeLayout? = null
        updateReady { current ->
            layoutToPersist = null
            val nextLayout = when {
                appsChanged && settingsLayoutChanged -> {
                    val resized = syncHomeLayout.changeGrid(
                        layout = current.layout,
                        grid = snapshot.settings.grid,
                        autoArrange = false,
                    )
                    syncHomeLayout.sync(resized, snapshot.sortedApps, snapshot.settings.autoArrange)
                }
                appsChanged -> syncHomeLayout.sync(current.layout, snapshot.sortedApps, snapshot.settings.autoArrange)
                settingsLayoutChanged -> syncHomeLayout.changeGrid(
                    layout = current.layout,
                    grid = snapshot.settings.grid,
                    autoArrange = snapshot.settings.autoArrange,
                )
                else -> current.layout
            }
            if ((appsChanged || settingsLayoutChanged) && nextLayout != current.layout) {
                layoutToPersist = nextLayout
            }
            val nextLibrary = computeLibraryGroups(nextLayout, snapshot)
            current.copy(
                apps = snapshot.appsByKey,
                sortedApps = snapshot.sortedApps,
                layout = nextLayout,
                newAppKeys = snapshot.newAppKeys,
                badgeCounts = snapshot.badgeCounts,
                libraryGroups = if (nextLibrary == current.libraryGroups) current.libraryGroups else nextLibrary,
                settings = snapshot.settings,
                weather = weather,
                suggestedApps = snapshot.suggestedApps,
                widgetPhotoUris = snapshot.photoUris,
                widgetThemes = themes,
            )
        }
        layoutToPersist?.let(::persist)
    }

    // region Trang hiện tại & chế độ sửa

    /** Ghi nhận trang Home đang xem vào [SavedStateHandle] và state để khôi phục sau process death. */
    fun onHomePageSelected(page: Int) {
        savedStateHandle[KEY_LAST_HOME_PAGE] = page
        updateReady { if (it.lastHomePage == page) it else it.copy(lastHomePage = page) }
    }

    /** Vào chế độ sửa: icon lắc, kéo thả được và hiện thanh chỉnh sửa. */
    fun enterEditMode() = updateReady { it.copy(isEditMode = true, isSelectMode = false, selectedKeys = emptySet()) }

    /** Thoát chế độ sửa. Bố cục đã được lưu sau mỗi thay đổi nên không cần lưu thêm. */
    fun exitEditMode() = updateReady { it.copy(isEditMode = false) }

    // endregion

    // region Chế độ chọn nhiều app

    /** Vào chế độ chọn với [key] được chọn sẵn; đang chọn dở thì giữ các mục đã chọn. App trên Dock không chọn được. */
    fun enterSelectMode(key: String) = updateReady {
        val selected = if (it.layout.pageIndexOf(key) >= 0) it.selectedKeys + key else it.selectedKeys
        it.copy(isEditMode = false, isSelectMode = true, selectedKeys = selected)
    }

    /** Thoát chế độ chọn và bỏ chọn tất cả. */
    fun exitSelectMode() = updateReady { it.copy(isSelectMode = false, selectedKeys = emptySet()) }

    /** Chọn hoặc bỏ chọn một app hay widget trên trang Home. */
    fun toggleSelected(key: String) = updateReady {
        if (!it.isSelectMode || it.layout.pageIndexOf(key) < 0) return@updateReady it
        it.copy(selectedKeys = if (key in it.selectedKeys) it.selectedKeys - key else it.selectedKeys + key)
    }

    // endregion

    // region Bố cục màn Home: kéo thả, Dock, trang, lưới

    /**
     * Thả icon đang kéo vào [target]. Trả về bố cục mới, hoặc null nếu không thả được
     * (ví dụ Dock đã đầy) để màn hình đưa icon về chỗ cũ.
     */
    fun moveItem(key: String, target: DropTarget): HomeLayout? {
        val current = _uiState.value as? LauncherUiState.Ready ?: return null
        val next = HomeLayoutReducer.moveItem(
            current.layout,
            key,
            target,
            autoArrange = current.settings.autoArrange,
        )
        if (next == null) {
            if (target is DropTarget.Dock) _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_dock_full))
            return null
        }
        applyLayoutChange { next }
        return (_uiState.value as? LauncherUiState.Ready)?.layout
    }

    /** Bố cục xem trước khi đang kéo (giữ trang trống để chỉ số trang không đổi). Không lưu. */
    fun previewMove(key: String, target: DropTarget): HomeLayout? {
        val current = _uiState.value as? LauncherUiState.Ready ?: return null
        return HomeLayoutReducer.moveItem(
            current.layout,
            key,
            target,
            dropEmptyPages = false,
            autoArrange = current.settings.autoArrange,
        )
    }

    /** Gỡ các mục [keys] khỏi màn hình chính; app vẫn còn trong Thư viện, widget thì mất hẳn. */
    fun removeFromHome(keys: Set<String>) {
        if (_uiState.value !is LauncherUiState.Ready) return
        applyLayoutChange { HomeLayoutReducer.removeFromHome(it, keys) }
        if (keys.any { HomeWidget.parse(it)?.kind == WidgetKind.PHOTO }) {
            viewModelScope.launch { manageWidgets.removePhotos(keys) }
        }
    }

    /**
     * Ẩn app khỏi màn Home, Dock, Thư viện và tìm kiếm. Hiện lại ở màn "Hidden apps" trong cài đặt;
     * app hiện lại nằm ở ô trống cuối màn Home, giống app mới cài.
     */
    fun hideApp(key: String) {
        viewModelScope.launch {
            appActions.hideApp(key).onFailure {
                _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_hide_failed))
            }
        }
    }

    /** Đưa app từ Thư viện ra màn hình chính. */
    fun addToHome(key: String) = applyLayoutChange { HomeLayoutReducer.addToHome(it, key) }

    /** Đổi kích thước lưới Home, icon và widget được xếp lại cho vừa. */
    fun changeGrid(grid: GridSize) = applyLayoutChange { HomeLayoutReducer.changeGrid(it, grid) }

    /**
     * Mọi thay đổi bố cục đi qua đây: tính bố cục mới, hiện lên rồi lưu lại.
     * Đang bật Auto arrange thì icon được dồn lại sau mỗi thay đổi.
     * [transform] trả về null khi không thực hiện được; bố cục không đổi thì không làm gì.
     */
    private fun applyLayoutChange(transform: (HomeLayout) -> HomeLayout?) {
        var layoutToPersist: HomeLayout? = null
        updateReady { current ->
            layoutToPersist = null
            val rawNext = transform(current.layout) ?: return@updateReady current
            val next = syncHomeLayout.arrange(rawNext, current.settings.autoArrange)
            if (next == current.layout) return@updateReady current
            layoutToPersist = next
            val snapshot = homeSnapshot.value
            val nextLibrary = if (snapshot != null) computeLibraryGroups(next, snapshot) else current.libraryGroups
            current.copy(
                layout = next,
                libraryGroups = if (nextLibrary == current.libraryGroups) current.libraryGroups else nextLibrary,
            )
        }
        layoutToPersist?.let(::persist)
    }

    /** Lưu bố cục (kể cả lưới) ở luồng nền; thay đổi liên tiếp thì chỉ cần lần lưu cuối. */
    private fun persist(layout: HomeLayout) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            syncHomeLayout.save(layout).onFailure {
                _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_save_failed))
            }
        }
    }

    // endregion

    // region Widget và dữ liệu cho widget

    /** Thêm widget vào trang [page] (trang đang xem). */
    fun addWidget(kind: WidgetKind, size: WidgetSize, page: Int) {
        if (_uiState.value !is LauncherUiState.Ready) return
        viewModelScope.launch {
            // Gán theme trước để widget hiện ra là đúng giao diện ngay.
            val key = manageWidgets.addWidget(kind)
            applyLayoutChange { layout ->
                HomeLayoutReducer.addWidget(layout, key, size.spanX(layout.grid), size.spanY(), page)
            }
            when (kind) {
                WidgetKind.WEATHER -> refreshWeather(force = false)
                WidgetKind.CALENDAR -> refreshCalendar()
                else -> Unit
            }
        }
    }

    /** Đổi cỡ widget [key] sang [size] trên trang hiện tại. */
    fun resizeWidget(key: String, size: WidgetSize) =
        applyLayoutChange { HomeLayoutReducer.resizeWidget(it, key, size) }

    /** Lưu ảnh đã chọn cho widget Ảnh [widgetKey] trên luồng nền và đồng bộ qua snapshot. */
    fun setWidgetPhoto(widgetKey: String, uri: Uri) {
        viewModelScope.launch { manageWidgets.setWidgetPhoto(widgetKey, uri) }
    }

    /** Xoá widget khỏi màn Home và dọn ảnh nếu là widget Ảnh. */
    fun removeWidget(key: String) {
        if (_uiState.value !is LauncherUiState.Ready) return
        applyLayoutChange { HomeLayoutReducer.removeWidget(it, key) }
        if (HomeWidget.parse(key)?.kind == WidgetKind.PHOTO) {
            viewModelScope.launch { manageWidgets.removePhoto(key) }
        }
    }

    /** Gọi khi về màn Home hoặc sang giờ mới: tải lại thời tiết (nếu đã cũ) và lịch cho các widget đang có. */
    fun refreshWidgetData() {
        val state = _uiState.value as? LauncherUiState.Ready ?: return
        if (manageWidgets.hasWidget(state.layout, WidgetKind.WEATHER)) refreshWeather(force = false)
        if (manageWidgets.hasWidget(state.layout, WidgetKind.CALENDAR)) refreshCalendar()
    }

    /** Tải lại thời tiết nếu đã cũ; [force] = true thì luôn tải. */
    fun refreshWeather(force: Boolean) {
        viewModelScope.launch { manageWidgets.refreshWeather(force) }
    }

    /** Đọc lại sự kiện sắp tới; chưa có quyền thì widget sẽ mời cấp quyền. */
    fun refreshCalendar() {
        viewModelScope.launch {
            val calendarState = manageWidgets.refreshCalendar()
            updateReady { it.copy(calendar = calendarState) }
        }
    }

    /** Tìm thành phố cho widget Thời tiết; gõ liên tục thì chỉ tìm chuỗi cuối cùng. */
    fun searchWeatherPlaces(query: String) {
        placeSearchJob?.cancel()
        val text = query.trim()
        if (text.length < MIN_PLACE_QUERY) {
            updateReady { it.copy(placeSearch = PlaceSearchState(query = text)) }
            return
        }
        updateReady {
            it.copy(placeSearch = it.placeSearch.copy(query = text, isLoading = true, failed = false))
        }
        placeSearchJob = viewModelScope.launch {
            delay(PLACE_SEARCH_DEBOUNCE_MS)
            val result = manageWidgets.searchWeatherPlaces(text)
            updateReady {
                it.copy(
                    placeSearch = PlaceSearchState(
                        query = text,
                        results = result.getOrDefault(emptyList()),
                        failed = result.isFailure,
                    ),
                )
            }
        }
    }

    /** Đóng hộp thoại chọn thành phố: huỷ lần tìm đang chạy và xoá kết quả. */
    fun clearPlaceSearch() {
        placeSearchJob?.cancel()
        updateReady { it.copy(placeSearch = PlaceSearchState()) }
    }

    /** Chọn thành phố cho widget Thời tiết; null = dùng vị trí hiện tại của máy. */
    fun setWeatherPlace(place: WeatherPlace?) {
        viewModelScope.launch {
            manageWidgets.setWeatherPlace(place).onFailure {
                _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_weather_failed))
            }
        }
    }

    // endregion

    // region Hiệu ứng chuyển trang và hình nền

    /** Đổi hiệu ứng khi vuốt trang và lưu lại. */
    fun setPageTransition(transition: PageTransition) {
        val current = _uiState.value as? LauncherUiState.Ready ?: return
        if (current.settings.transition == transition) return
        viewModelScope.launch {
            appearance.setPageTransition(transition).onFailure {
                _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_save_failed))
            }
        }
    }

    /** Đặt hình nền có sẵn, vẽ theo kích thước màn hình (px). */
    fun applyWallpaperPreset(preset: WallpaperPreset, screenWidth: Int, screenHeight: Int) {
        viewModelScope.launch {
            onWallpaperResult(appearance.applyWallpaperPreset(preset, screenWidth, screenHeight))
        }
    }

    /** Đặt ảnh người dùng chọn trong máy làm hình nền. */
    fun applyWallpaperImage(uri: Uri, screenWidth: Int, screenHeight: Int) {
        viewModelScope.launch {
            onWallpaperResult(appearance.applyWallpaperImage(uri, screenWidth, screenHeight))
        }
    }

    /** Đặt xong thì báo màn Home làm lại ảnh nền mờ, lỗi thì báo cho người dùng. */
    private fun onWallpaperResult(result: Result<Unit>) {
        result
            .onSuccess { _events.tryEmit(LauncherEvent.WallpaperChanged) }
            .onFailure { _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_wallpaper_failed)) }
    }

    // endregion

    // region Mở app, tìm kiếm, badge và Thư viện

    /** Gọi khi vừa mở app từ launcher: bỏ chấm "mới" và tăng số lần mở. */
    fun onAppLaunched(key: String) {
        viewModelScope.launch { appActions.markAppLaunched(key) }
    }

    /** Ghi nhận lần mở app để cập nhật danh sách gợi ý cho widget Gợi ý ứng dụng. */
    fun recordAppLaunch(appKey: String) {
        viewModelScope.launch { appActions.recordAppLaunch(appKey) }
    }

    /** Kiểm tra lại quyền Notification Listener Access khi quay về màn Home. */
    fun refreshBadgeAccessStatus() {
        viewModelScope.launch { appActions.refreshBadgeAccessStatus() }
    }

    /** App có tên chứa [query], không phân biệt hoa thường; [query] trống thì không trả về app nào. */
    fun searchApps(query: String): List<LauncherApp> {
        val state = _uiState.value as? LauncherUiState.Ready ?: return emptyList()
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        return state.sortedApps.filter { it.label.contains(text, ignoreCase = true) }
    }

    /** Tính lại các box của Thư viện; khi chưa có lượt mở nào thì Gợi ý lấy app trên Dock và trang đầu. */
    private fun computeLibraryGroups(layout: HomeLayout, snapshot: HomeSnapshot): List<LibraryGroup<LauncherApp>> {
        val fallback = layout.dock + layout.pages.firstOrNull().orEmpty().map { it.key }
        return LibraryGrouper.group(
            apps = snapshot.sortedApps,
            keyOf = { it.key },
            categoryOf = { it.category },
            installTimeOf = { it.firstInstallTime },
            launchCounts = snapshot.usage.launchCounts,
            fallbackSuggestionKeys = fallback,
            customFolders = snapshot.libraryConfig.customFolders,
            appFolderOverrides = snapshot.libraryConfig.appFolderOverrides,
        )
    }

    private inline fun updateReady(transform: (LauncherUiState.Ready) -> LauncherUiState.Ready) {
        _uiState.update { state ->
            if (state is LauncherUiState.Ready) transform(state) else state
        }
    }

    // endregion

    private companion object {
        const val KEY_LAST_HOME_PAGE = "last_home_page"
        const val MIN_PLACE_QUERY = 2
        const val PLACE_SEARCH_DEBOUNCE_MS = 350L
    }
}
