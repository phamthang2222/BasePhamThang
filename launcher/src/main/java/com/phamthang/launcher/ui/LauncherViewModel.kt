package com.phamthang.launcher.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.R
import com.phamthang.launcher.badge.BadgeNotificationRepository
import com.phamthang.launcher.library.AppLibraryConfig
import com.phamthang.launcher.library.AppLibraryRepository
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
import com.phamthang.launcher.repository.HiddenAppsRepository
import com.phamthang.launcher.repository.HomeLayoutRepository
import com.phamthang.launcher.repository.LauncherSettingsRepository
import com.phamthang.launcher.repository.WeatherRepository
import com.phamthang.launcher.repository.WidgetPrefsStore
import com.phamthang.launcher.repository.preferredDockKeys
import com.phamthang.launcher.theme.LauncherThemeRepository
import com.phamthang.launcher.theme.WidgetThemeRef
import com.phamthang.launcher.theme.apply.ThemeFileStore
import com.phamthang.launcher.ui.homewidget.HomeWidgetTheme
import com.phamthang.launcher.utils.HomeLayoutReducer
import com.phamthang.launcher.utils.LibraryGrouper
import com.phamthang.launcher.wallpaper.LauncherWallpaperRepository
import com.phamthang.launcher.wallpaper.WallpaperPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/**
 * Giữ và thay đổi trạng thái màn Home.
 *
 * Cách tính vị trí icon nằm ở [HomeLayoutReducer] (hàm thuần, có unit test); lớp này lo thứ tự thao tác,
 * lưu xuống bộ nhớ và tải dữ liệu cho widget.
 */
@HiltViewModel
class LauncherViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val layoutRepository: HomeLayoutRepository,
    private val hiddenAppsRepository: HiddenAppsRepository,
    private val usageRepository: AppUsageRepository,
    private val wallpaperRepository: LauncherWallpaperRepository,
    private val settingsRepository: LauncherSettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val calendarRepository: CalendarRepository,
    private val appLibraryRepository: AppLibraryRepository,
    private val badgeRepository: BadgeNotificationRepository,
    private val widgetPrefsStore: WidgetPrefsStore,
    private val themeRepository: LauncherThemeRepository,
    private val themeFiles: ThemeFileStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<LauncherEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<LauncherEvent> = _events.asSharedFlow()

    private var hasLoadedLayout = false
    var lastHomePage: Int = 0
    private var saveJob: Job? = null
    private var usage = AppUsage()
    private var libraryConfig = AppLibraryConfig()
    private var placeSearchJob: Job? = null
    private var recentAppKeys: List<String> = emptyList()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val photos = widgetPrefsStore.getPhotoUris()
            val recent = widgetPrefsStore.getRecentAppKeys()
            recentAppKeys = recent
            _uiState.update { state ->
                state.copy(
                    widgetPhotoUris = photos,
                    suggestedApps = computeSuggestedApps(state.sortedApps, recent),
                )
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect(::onSettingsChanged)
        }
        viewModelScope.launch {
            // App đang ẩn được coi như chưa cài: không có trên Home, Dock, Thư viện hay kết quả tìm kiếm.
            combine(appRepository.observeApps(), hiddenAppsRepository.hiddenKeys) { apps, hidden ->
                apps.filterNot { it.key in hidden }
            }.distinctUntilChanged().collect { apps -> onAppsChanged(apps) }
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
        viewModelScope.launch {
            themeRepository.state
                .map { it.widgetThemes }
                .distinctUntilChanged()
                .map(::withDownloadedBackgrounds)
                .flowOn(Dispatchers.IO)
                .collect { themes -> _uiState.update { it.copy(widgetThemes = themes) } }
        }
        viewModelScope.launch {
            layoutRepository.layoutRevision.collect { reloadLayoutFromExternalChange() }
        }
        viewModelScope.launch {
            appLibraryRepository.config.collect { config ->
                libraryConfig = config
                _uiState.update { it.withLibrary() }
            }
        }
        viewModelScope.launch {
            badgeRepository.badgeCounts.collect { counts ->
                _uiState.update { if (it.badgeCounts == counts) it else it.copy(badgeCounts = counts) }
            }
        }
    }

    /** Ghép theme của từng widget với ảnh nền đã tải; widget mất ảnh thì trở về giao diện gốc. */
    private fun withDownloadedBackgrounds(themes: Map<String, WidgetThemeRef>): Map<String, HomeWidgetTheme> =
        buildMap {
            themes.forEach { (key, ref) ->
                val kind = HomeWidget.parse(key)?.kind ?: return@forEach
                val backgrounds = themeFiles.widgetBackgrounds(ref.themeId, ref.version, kind)
                if (backgrounds.isNotEmpty()) put(key, HomeWidgetTheme(ref.colors, backgrounds))
            }
        }

    /** Đọc lại bố cục khi bên ngoài (ví dụ màn Theme) thêm widget; không gọi persist() để tránh vòng lặp. */
    private suspend fun reloadLayoutFromExternalChange() {
        if (!hasLoadedLayout) return
        val saved = layoutRepository.load().getOrNull() ?: return
        val next = arranged(synced(saved, _uiState.value.sortedApps))
        _uiState.update { it.copy(layout = next).withLibrary() }
        refreshWidgetData()
    }

    /**
     * Danh sách app (không gồm app đang ẩn) vừa đọc xong hoặc vừa thay đổi (cài, gỡ, cập nhật, ẩn, hiện lại).
     * Lần đầu thì đọc bố cục đã lưu, chưa có thì tạo mặc định; sau đó thêm app mới và bỏ app đã gỡ khỏi bố cục.
     */
    private suspend fun onAppsChanged(apps: List<LauncherApp>) {
        val keys = apps.map { it.key }
        val wasLoaded = hasLoadedLayout
        val baseLayout = if (hasLoadedLayout) {
            _uiState.value.layout
        } else {
            hasLoadedLayout = true
            val settings = settingsRepository.settings.first()
            _uiState.update { it.copy(settings = settings) }
            val saved = layoutRepository.loadOrDefault(keys, appRepository.preferredDockKeys(apps))
            // Lưới có thể vừa được đổi ở màn "Home layout" trong lúc đang đọc bố cục.
            HomeLayoutReducer.changeGrid(saved, _uiState.value.settings.grid)
        }
        val layout = arranged(synced(baseLayout, apps))
        _uiState.update {
            it.copy(
                isLoading = false,
                apps = apps.associateBy { app -> app.key },
                sortedApps = apps,
                layout = layout,
                newAppKeys = usage.newAppKeys(apps),
                suggestedApps = computeSuggestedApps(apps, recentAppKeys),
            ).withLibrary()
        }
        persist(layout)
        if (!wasLoaded) refreshWidgetData()
    }

    /**
     * [layout] sau khi khớp với danh sách [apps] đang có. Bố cục lưu từ bản cũ chưa có mục Setting của launcher
     * thì mục này được đặt ở ô đầu tiên, thay vì cuối màn Home như app mới cài.
     */
    private fun synced(layout: HomeLayout, apps: List<LauncherApp>): HomeLayout {
        val settingsKey = apps.firstOrNull { it.isLauncherSettings }?.key
        val base = if (settingsKey == null) layout else HomeLayoutReducer.addFirstIfMissing(layout, settingsKey)
        return HomeLayoutReducer.reconcile(base, apps.map { it.key })
    }

    /**
     * Tuỳ chọn vừa đổi, ở màn Home hoặc ở màn "Home layout" của app (màn Home khi đó vẫn chạy ngầm):
     * xếp lại icon nếu lưới khác, và dồn icon nếu vừa bật Auto arrange.
     */
    private fun onSettingsChanged(settings: LauncherSettings) {
        _uiState.update { it.copy(settings = settings) }
        // Chưa đọc xong bố cục: onAppsChanged sẽ áp dụng các tuỳ chọn này.
        if (_uiState.value.isLoading) return
        applyLayoutChange { HomeLayoutReducer.changeGrid(it, settings.grid) }
    }

    // region Chế độ sửa

    /** Vào chế độ sửa: icon lắc, kéo thả được và hiện thanh chỉnh sửa. */
    fun enterEditMode() = _uiState.update { it.copy(isEditMode = true, isSelectMode = false, selectedKeys = emptySet()) }

    /** Thoát chế độ sửa. Bố cục đã được lưu sau mỗi thay đổi nên không cần lưu thêm. */
    fun exitEditMode() = _uiState.update { it.copy(isEditMode = false) }

    // endregion

    // region Chế độ chọn nhiều app

    /** Vào chế độ chọn với [key] được chọn sẵn; đang chọn dở thì giữ các mục đã chọn. App trên Dock không chọn được. */
    fun enterSelectMode(key: String) = _uiState.update {
        val selected = if (it.layout.pageIndexOf(key) >= 0) it.selectedKeys + key else it.selectedKeys
        it.copy(isEditMode = false, isSelectMode = true, selectedKeys = selected)
    }

    /** Thoát chế độ chọn và bỏ chọn tất cả. */
    fun exitSelectMode() = _uiState.update { it.copy(isSelectMode = false, selectedKeys = emptySet()) }

    /** Chọn hoặc bỏ chọn một app hay widget trên trang Home. */
    fun toggleSelected(key: String) = _uiState.update {
        if (!it.isSelectMode || it.layout.pageIndexOf(key) < 0) return@update it
        it.copy(selectedKeys = if (key in it.selectedKeys) it.selectedKeys - key else it.selectedKeys + key)
    }

    // endregion

    // region Bố cục màn Home: kéo thả, Dock, trang, lưới

    /**
     * Thả icon đang kéo vào [target]. Trả về bố cục mới, hoặc null nếu không thả được
     * (ví dụ Dock đã đầy) để màn hình đưa icon về chỗ cũ.
     */
    fun moveItem(key: String, target: DropTarget): HomeLayout? {
        val current = _uiState.value.layout
        val next = HomeLayoutReducer.moveItem(current, key, target, autoArrange = isAutoArrange)
        if (next == null) {
            if (target is DropTarget.Dock) _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_dock_full))
            return null
        }
        applyLayoutChange { next }
        return _uiState.value.layout
    }

    /** Bố cục xem trước khi đang kéo (giữ trang trống để chỉ số trang không đổi). Không lưu. */
    fun previewMove(key: String, target: DropTarget): HomeLayout? =
        HomeLayoutReducer.moveItem(
            _uiState.value.layout, key, target, dropEmptyPages = false, autoArrange = isAutoArrange,
        )

    /** Gỡ các mục [keys] khỏi màn hình chính; app vẫn còn trong Thư viện, widget thì mất hẳn. */
    fun removeFromHome(keys: Set<String>) {
        applyLayoutChange { HomeLayoutReducer.removeFromHome(it, keys) }
        val removedPhotoKeys = keys.filter { HomeWidget.parse(it)?.kind == WidgetKind.PHOTO }
        if (removedPhotoKeys.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                removedPhotoKeys.forEach { widgetPrefsStore.removePhoto(it) }
                _uiState.update { it.copy(widgetPhotoUris = it.widgetPhotoUris - removedPhotoKeys.toSet()) }
            }
        }
    }

    /**
     * Ẩn app khỏi màn Home, Dock, Thư viện và tìm kiếm. Hiện lại ở màn "Hidden apps" trong cài đặt;
     * app hiện lại nằm ở ô trống cuối màn Home, giống app mới cài.
     */
    fun hideApp(key: String) {
        viewModelScope.launch {
            hiddenAppsRepository.hide(key).onFailure {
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
        val current = _uiState.value.layout
        val next = arranged(transform(current) ?: return)
        if (next == current) return
        _uiState.update { it.copy(layout = next).withLibrary() }
        persist(next)
    }

    private val isAutoArrange: Boolean get() = _uiState.value.settings.autoArrange

    /** [layout] sau khi dồn icon nếu đang bật Auto arrange, ngược lại giữ nguyên. */
    private fun arranged(layout: HomeLayout): HomeLayout =
        if (isAutoArrange) HomeLayoutReducer.autoArrange(layout) else layout

    /** Lưu bố cục (kể cả lưới) ở luồng nền; thay đổi liên tiếp thì chỉ cần lần lưu cuối. */
    private fun persist(layout: HomeLayout) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            layoutRepository.save(layout).onFailure {
                _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_save_failed))
            }
        }
    }

    // endregion

    // region Widget và dữ liệu cho widget

    /** Thêm widget vào trang [page] (trang đang xem). */
    fun addWidget(kind: WidgetKind, size: WidgetSize, page: Int) {
        val key = HomeWidget.createKey(kind, UUID.randomUUID().toString().take(WIDGET_ID_LENGTH))
        viewModelScope.launch {
            // Gán theme trước để widget hiện ra là đúng giao diện ngay.
            themeRepository.assignThemeToNewWidget(key)
            val grid = _uiState.value.layout.grid
            applyLayoutChange { HomeLayoutReducer.addWidget(it, key, size.spanX(grid), size.spanY(), page) }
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

    /** Lưu ảnh đã chọn cho widget Ảnh [widgetKey] trên luồng nền và cập nhật state. */
    fun setWidgetPhoto(widgetKey: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val savedPath = widgetPrefsStore.saveWidgetPhoto(widgetKey, uri) ?: return@launch
            _uiState.update { state ->
                state.copy(widgetPhotoUris = state.widgetPhotoUris + (widgetKey to savedPath))
            }
        }
    }

    /** Xoá widget khỏi màn Home và dọn ảnh nếu là widget Ảnh. */
    fun removeWidget(key: String) {
        applyLayoutChange { HomeLayoutReducer.removeWidget(it, key) }
        if (HomeWidget.parse(key)?.kind == WidgetKind.PHOTO) {
            viewModelScope.launch(Dispatchers.IO) {
                widgetPrefsStore.removePhoto(key)
                _uiState.update { it.copy(widgetPhotoUris = it.widgetPhotoUris - key) }
            }
        }
    }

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
        if (_uiState.value.settings.transition == transition) return
        viewModelScope.launch {
            settingsRepository.update { it.copy(transition = transition) }.onFailure {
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

    /** Ghi nhận lần mở app để cập nhật danh sách gợi ý cho widget Gợi ý ứng dụng. */
    fun recordAppLaunch(appKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            widgetPrefsStore.recordAppLaunch(appKey)
            val recent = widgetPrefsStore.getRecentAppKeys()
            recentAppKeys = recent
            _uiState.update { state ->
                state.copy(suggestedApps = computeSuggestedApps(state.sortedApps, recent))
            }
        }
    }

    private fun computeSuggestedApps(sortedApps: List<LauncherApp>, recentKeys: List<String>): List<LauncherApp> {
        if (sortedApps.isEmpty()) return emptyList()
        val appsByKey = sortedApps.associateBy { it.key }
        val result = ArrayList<LauncherApp>(SUGGESTED_APP_LIMIT)
        val seen = HashSet<String>(SUGGESTED_APP_LIMIT)
        for (key in recentKeys) {
            val app = appsByKey[key] ?: continue
            if (seen.add(key)) {
                result.add(app)
                if (result.size >= SUGGESTED_APP_LIMIT) return result
            }
        }
        for (app in sortedApps) {
            // Mục Setting luôn đứng đầu danh sách: chỉ gợi ý khi người dùng thật sự hay mở nó.
            if (!app.isLauncherSettings && seen.add(app.key)) {
                result.add(app)
                if (result.size >= SUGGESTED_APP_LIMIT) return result
            }
        }
        return result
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
            customFolders = libraryConfig.customFolders,
            appFolderOverrides = libraryConfig.appFolderOverrides,
        )
        return if (groups == libraryGroups) this else copy(libraryGroups = groups)
    }

    // endregion

    private companion object {
        const val WIDGET_ID_LENGTH = 8
        const val SUGGESTED_APP_LIMIT = 4
        const val CALENDAR_EVENT_LIMIT = 3
        const val CALENDAR_WINDOW_MS = 2 * 24 * 60 * 60 * 1000L
        const val MIN_PLACE_QUERY = 2
        const val PLACE_SEARCH_DEBOUNCE_MS = 350L
    }
}
