package com.phamthang.launcher.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.R
import com.phamthang.launcher.model.AppUsage
import com.phamthang.launcher.model.CalendarState
import com.phamthang.launcher.model.DropTarget
import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.model.HomeWidget
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.model.LauncherSettings
import com.phamthang.launcher.model.PageTransition
import com.phamthang.launcher.model.WeatherPlace
import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.model.WidgetSize
import com.phamthang.launcher.repository.AppRepository
import com.phamthang.launcher.repository.AppUsageRepository
import com.phamthang.launcher.repository.CalendarRepository
import com.phamthang.launcher.repository.HomeLayoutRepository
import com.phamthang.launcher.repository.LauncherSettingsRepository
import com.phamthang.launcher.repository.WeatherRepository
import com.phamthang.launcher.repository.preferredDockKeys
import com.phamthang.launcher.utils.HomeLayoutReducer
import com.phamthang.launcher.utils.LibraryGrouper
import com.phamthang.launcher.wallpaper.LauncherWallpaperRepository
import com.phamthang.launcher.wallpaper.WallpaperPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/**
 * Giữ và thay đổi trạng thái màn Home.
 *
 * Cách tính vị trí icon nằm ở [HomeLayoutReducer] (hàm thuần, có unit test); lớp này lo thứ tự thao tác,
 * Hoàn tác / Làm lại, lưu xuống bộ nhớ và tải dữ liệu cho widget.
 */
@HiltViewModel
class LauncherViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val layoutRepository: HomeLayoutRepository,
    private val usageRepository: AppUsageRepository,
    private val wallpaperRepository: LauncherWallpaperRepository,
    private val settingsRepository: LauncherSettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val calendarRepository: CalendarRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<LauncherEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<LauncherEvent> = _events.asSharedFlow()

    /** Các bố cục trước đó để Hoàn tác, và các bố cục vừa hoàn tác để Làm lại. Xoá khi vào hoặc thoát chế độ sửa. */
    private val undoStack = ArrayDeque<HomeLayout>()
    private val redoStack = ArrayDeque<HomeLayout>()
    private var hasLoadedLayout = false
    private var saveJob: Job? = null
    private var usage = AppUsage()

    /** Lưới đã lưu trong cài đặt, để chỉ ghi lại khi thật sự đổi. */
    private var savedGrid: GridSize? = null
    private var placeSearchJob: Job? = null

    init {
        viewModelScope.launch {
            appRepository.observeApps().collect { apps -> onAppsChanged(apps) }
        }
        viewModelScope.launch {
            weatherRepository.state.collect { weather -> _uiState.update { it.copy(weather = weather) } }
        }
        viewModelScope.launch {
            usageRepository.observeUsage().collect { newUsage ->
                usage = newUsage
                _uiState.update { it.copy(newAppKeys = newUsage.newAppKeys(it.sortedApps)).withLibrary() }
            }
        }
    }

    /**
     * Danh sách app vừa đọc xong hoặc vừa thay đổi (cài, gỡ, cập nhật).
     * Lần đầu thì đọc bố cục đã lưu, chưa có thì tạo mặc định; sau đó thêm app mới và bỏ app đã gỡ khỏi bố cục.
     */
    private suspend fun onAppsChanged(apps: List<LauncherApp>) {
        val keys = apps.map { it.key }
        val wasLoaded = hasLoadedLayout
        val baseLayout = if (hasLoadedLayout) {
            _uiState.value.layout
        } else {
            hasLoadedLayout = true
            val settings = settingsRepository.load().getOrDefault(LauncherSettings())
            savedGrid = settings.grid
            _uiState.update { it.copy(pageTransition = settings.transition) }
            // Lưới lưu trong cài đặt; reconcile bên dưới sửa các ô không vừa lưới.
            layoutRepository.load().getOrNull()?.copy(grid = settings.grid)
                ?: HomeLayoutReducer.createDefault(keys, appRepository.preferredDockKeys(apps), settings.grid)
        }
        val layout = HomeLayoutReducer.reconcile(baseLayout, keys)
        _uiState.update {
            it.copy(
                isLoading = false,
                apps = apps.associateBy { app -> app.key },
                sortedApps = apps,
                layout = layout,
                newAppKeys = usage.newAppKeys(apps),
            ).withLibrary()
        }
        persist(layout)
        if (!wasLoaded) refreshWidgetData()
    }

    // region Chế độ sửa, Hoàn tác và Làm lại

    /** Vào chế độ sửa; lịch sử Hoàn tác bắt đầu lại từ đầu. */
    fun enterEditMode() {
        if (_uiState.value.isEditMode) return
        undoStack.clear()
        redoStack.clear()
        _uiState.update { it.copy(isEditMode = true, canUndo = false, canRedo = false) }
    }

    /** Thoát chế độ sửa. Bố cục đã được lưu sau mỗi thay đổi nên không cần lưu thêm. */
    fun exitEditMode() {
        undoStack.clear()
        redoStack.clear()
        _uiState.update { it.copy(isEditMode = false, canUndo = false, canRedo = false) }
    }

    /** Quay lại bố cục trước thay đổi gần nhất. */
    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.layout)
        commit(previous)
    }

    /** Làm lại thay đổi vừa hoàn tác. */
    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.layout)
        commit(next)
    }

    // endregion

    // region Bố cục màn Home: kéo thả, Dock, trang, lưới

    /**
     * Thả icon đang kéo vào [target]. Trả về bố cục mới, hoặc null nếu không thả được
     * (ví dụ Dock đã đầy) để màn hình đưa icon về chỗ cũ.
     */
    fun moveItem(key: String, target: DropTarget): HomeLayout? {
        val current = _uiState.value.layout
        val next = HomeLayoutReducer.moveItem(current, key, target)
        if (next == null) {
            if (target is DropTarget.Dock) _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_dock_full))
            return null
        }
        applyLayoutChange { next }
        return _uiState.value.layout
    }

    /** Bố cục xem trước khi đang kéo (giữ trang trống để chỉ số trang không đổi). Không lưu. */
    fun previewMove(key: String, target: DropTarget): HomeLayout? =
        HomeLayoutReducer.moveItem(_uiState.value.layout, key, target, dropEmptyPages = false)

    /** Chuyển app sang trang khác từ menu nhấn giữ. */
    fun moveToPage(key: String, targetPage: Int) =
        applyLayoutChange { HomeLayoutReducer.moveToPage(it, key, targetPage) }

    /** Thêm app vào Dock, hoặc bỏ ra nếu đang ở Dock. Dock đầy thì báo cho người dùng. */
    fun toggleDock(key: String) = applyLayoutChange { layout ->
        if (layout.isInDock(key)) {
            HomeLayoutReducer.removeFromDock(layout, key)
        } else {
            HomeLayoutReducer.addToDock(layout, key).also { result ->
                if (result == null) _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_dock_full))
            }
        }
    }

    /** Gỡ khỏi màn hình chính; app vẫn còn trong Thư viện. */
    fun removeFromHome(key: String) = applyLayoutChange { HomeLayoutReducer.removeFromHome(it, key) }

    /** Đưa app từ Thư viện ra màn hình chính. */
    fun addToHome(key: String) = applyLayoutChange { HomeLayoutReducer.addToHome(it, key) }

    /** Đổi kích thước lưới Home (có Undo/Redo như mọi thay đổi bố cục khác). */
    fun changeGrid(grid: GridSize) = applyLayoutChange { HomeLayoutReducer.changeGrid(it, grid) }

    /**
     * Mọi thay đổi bố cục đi qua đây: nhớ bố cục cũ để hoàn tác rồi áp dụng bố cục mới.
     * [transform] trả về null khi không thực hiện được; bố cục không đổi thì không ghi vào lịch sử.
     */
    private fun applyLayoutChange(transform: (HomeLayout) -> HomeLayout?) {
        val current = _uiState.value.layout
        val next = transform(current) ?: return
        if (next == current) return
        undoStack.addLast(current)
        if (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        redoStack.clear()
        commit(next)
    }

    /** Hiện bố cục mới và lưu lại. */
    private fun commit(layout: HomeLayout) {
        _uiState.update {
            it.copy(layout = layout, canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty()).withLibrary()
        }
        persist(layout)
    }

    /** Lưu bố cục ở luồng nền; thay đổi liên tiếp thì chỉ cần lần lưu cuối. */
    private fun persist(layout: HomeLayout) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            val gridResult = if (layout.grid != savedGrid) {
                settingsRepository.setGrid(layout.grid).onSuccess { savedGrid = layout.grid }
            } else {
                Result.success(Unit)
            }
            val layoutResult = layoutRepository.save(layout)
            if (gridResult.isFailure || layoutResult.isFailure) {
                _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_save_failed))
            }
        }
    }

    // endregion

    // region Widget và dữ liệu cho widget

    /** Thêm widget vào trang [page] (trang đang xem). */
    fun addWidget(kind: WidgetKind, size: WidgetSize, page: Int) {
        val key = HomeWidget.createKey(kind, UUID.randomUUID().toString().take(WIDGET_ID_LENGTH))
        val grid = _uiState.value.layout.grid
        applyLayoutChange { HomeLayoutReducer.addWidget(it, key, size.spanX(grid), size.spanY(), page) }
        when (kind) {
            WidgetKind.WEATHER -> refreshWeather(force = false)
            WidgetKind.CALENDAR -> refreshCalendar()
            else -> Unit
        }
    }

    /** Xoá widget khỏi màn Home. */
    fun removeWidget(key: String) = applyLayoutChange { HomeLayoutReducer.removeWidget(it, key) }

    /** Gọi khi về màn Home hoặc sang giờ mới: tải lại thời tiết (nếu đã cũ) và lịch cho các widget đang có. */
    fun refreshWidgetData() {
        val state = _uiState.value
        if (state.hasWidget(WidgetKind.WEATHER)) refreshWeather(force = false)
        if (state.hasWidget(WidgetKind.CALENDAR)) refreshCalendar()
    }

    /** Tải lại thời tiết nếu đã cũ; [force] = true thì luôn tải. */
    fun refreshWeather(force: Boolean) {
        viewModelScope.launch { weatherRepository.refresh(force) }
    }

    /** Đọc lại sự kiện sắp tới; chưa có quyền thì widget sẽ mời cấp quyền. */
    fun refreshCalendar() {
        viewModelScope.launch {
            val hasPermission = calendarRepository.hasPermission()
            val events = if (hasPermission) {
                calendarRepository.upcomingEvents(CALENDAR_EVENT_LIMIT, CALENDAR_WINDOW_MS).getOrDefault(emptyList())
            } else {
                emptyList()
            }
            _uiState.update { it.copy(calendar = CalendarState(hasPermission, events)) }
        }
    }

    /** Tìm thành phố cho widget Thời tiết; gõ liên tục thì chỉ tìm chuỗi cuối cùng. */
    fun searchWeatherPlaces(query: String) {
        placeSearchJob?.cancel()
        val text = query.trim()
        if (text.length < MIN_PLACE_QUERY) {
            _uiState.update { it.copy(placeSearch = PlaceSearchState(query = text)) }
            return
        }
        _uiState.update { it.copy(placeSearch = it.placeSearch.copy(query = text, isLoading = true, failed = false)) }
        placeSearchJob = viewModelScope.launch {
            delay(PLACE_SEARCH_DEBOUNCE_MS)
            val result = weatherRepository.searchPlaces(text)
            _uiState.update {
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
        _uiState.update { it.copy(placeSearch = PlaceSearchState()) }
    }

    /** Chọn thành phố cho widget Thời tiết; null = dùng vị trí hiện tại của máy. */
    fun setWeatherPlace(place: WeatherPlace?) {
        viewModelScope.launch {
            weatherRepository.setPlace(place).onFailure {
                _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_weather_failed))
            }
        }
    }

    // endregion

    // region Hiệu ứng chuyển trang và hình nền

    /** Đổi hiệu ứng khi vuốt trang và lưu lại. */
    fun setPageTransition(transition: PageTransition) {
        if (_uiState.value.pageTransition == transition) return
        _uiState.update { it.copy(pageTransition = transition) }
        viewModelScope.launch {
            settingsRepository.setTransition(transition).onFailure {
                _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_save_failed))
            }
        }
    }

    /** Đặt hình nền có sẵn, vẽ theo kích thước màn hình (px). */
    fun applyWallpaperPreset(preset: WallpaperPreset, screenWidth: Int, screenHeight: Int) {
        viewModelScope.launch {
            onWallpaperResult(wallpaperRepository.applyPreset(preset, screenWidth, screenHeight))
        }
    }

    /** Đặt ảnh người dùng chọn trong máy làm hình nền. */
    fun applyWallpaperImage(uri: Uri, screenWidth: Int, screenHeight: Int) {
        viewModelScope.launch {
            onWallpaperResult(wallpaperRepository.applyImage(uri, screenWidth, screenHeight))
        }
    }

    /** Đặt xong thì báo màn Home làm lại ảnh nền mờ, lỗi thì báo cho người dùng. */
    private fun onWallpaperResult(result: Result<Unit>) {
        result
            .onSuccess { _events.tryEmit(LauncherEvent.WallpaperChanged) }
            .onFailure { _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_wallpaper_failed)) }
    }

    // endregion

    // region Mở app, tìm kiếm và Thư viện

    /** Gọi khi vừa mở app từ launcher: bỏ chấm "mới" và tăng số lần mở. */
    fun onAppLaunched(key: String) {
        viewModelScope.launch { usageRepository.markLaunched(key) }
    }

    /** App có tên chứa [query], không phân biệt hoa thường; [query] trống thì không trả về app nào. */
    fun searchApps(query: String): List<LauncherApp> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        return _uiState.value.sortedApps.filter { it.label.contains(text, ignoreCase = true) }
    }

    /** Tính lại các box của Thư viện; khi chưa có lượt mở nào thì Gợi ý lấy app trên Dock và trang đầu. */
    private fun LauncherUiState.withLibrary(): LauncherUiState {
        val fallback = layout.dock + layout.pages.firstOrNull().orEmpty().map { it.key }
        val groups = LibraryGrouper.group(
            apps = sortedApps,
            keyOf = { it.key },
            categoryOf = { it.category },
            installTimeOf = { it.firstInstallTime },
            launchCounts = usage.launchCounts,
            fallbackSuggestionKeys = fallback,
        )
        return if (groups == libraryGroups) this else copy(libraryGroups = groups)
    }

    // endregion

    private companion object {
        const val MAX_HISTORY = 30
        const val WIDGET_ID_LENGTH = 8
        const val CALENDAR_EVENT_LIMIT = 3
        const val CALENDAR_WINDOW_MS = 2 * 24 * 60 * 60 * 1000L
        const val MIN_PLACE_QUERY = 2
        const val PLACE_SEARCH_DEBOUNCE_MS = 350L
    }
}
