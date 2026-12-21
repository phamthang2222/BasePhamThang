package com.phamthang.launcher.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.R
import com.phamthang.launcher.model.AppUsage
import com.phamthang.launcher.model.DropTarget
import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.model.LauncherSettings
import com.phamthang.launcher.model.PageTransition
import com.phamthang.launcher.repository.AppRepository
import com.phamthang.launcher.repository.AppUsageRepository
import com.phamthang.launcher.repository.HomeLayoutRepository
import com.phamthang.launcher.repository.LauncherSettingsRepository
import com.phamthang.launcher.utils.HomeLayoutReducer
import com.phamthang.launcher.utils.LibraryGrouper
import com.phamthang.launcher.wallpaper.LauncherWallpaperRepository
import com.phamthang.launcher.wallpaper.WallpaperPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LauncherViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val layoutRepository: HomeLayoutRepository,
    private val usageRepository: AppUsageRepository,
    private val wallpaperRepository: LauncherWallpaperRepository,
    private val settingsRepository: LauncherSettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<LauncherEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<LauncherEvent> = _events.asSharedFlow()

    private val undoStack = ArrayDeque<HomeLayout>()
    private val redoStack = ArrayDeque<HomeLayout>()
    private var hasLoadedLayout = false
    private var saveJob: Job? = null
    private var usage = AppUsage()
    private var savedGrid: GridSize? = null

    init {
        viewModelScope.launch {
            appRepository.observeApps().collect { apps -> onAppsChanged(apps) }
        }
        viewModelScope.launch {
            usageRepository.observeUsage().collect { newUsage ->
                usage = newUsage
                _uiState.update { it.copy(newAppKeys = newUsage.newAppKeys(it.sortedApps)).withLibrary() }
            }
        }
    }

    private suspend fun onAppsChanged(apps: List<LauncherApp>) {
        val keys = apps.map { it.key }
        val baseLayout = if (hasLoadedLayout) {
            _uiState.value.layout
        } else {
            hasLoadedLayout = true
            val settings = settingsRepository.load().getOrDefault(LauncherSettings())
            savedGrid = settings.grid
            _uiState.update { it.copy(pageTransition = settings.transition) }
            // Lưới lưu trong cài đặt; reconcile bên dưới sửa các ô không vừa lưới.
            layoutRepository.load().getOrNull()?.copy(grid = settings.grid)
                ?: HomeLayoutReducer.createDefault(keys, preferredDockKeys(apps), settings.grid)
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
    }

    private suspend fun preferredDockKeys(apps: List<LauncherApp>): List<String> =
        appRepository.preferredDockPackages().mapNotNull { pkg ->
            apps.firstOrNull { it.packageName == pkg }?.key
        }

    fun enterEditMode() {
        if (_uiState.value.isEditMode) return
        undoStack.clear()
        redoStack.clear()
        _uiState.update { it.copy(isEditMode = true, canUndo = false, canRedo = false) }
    }

    fun exitEditMode() {
        undoStack.clear()
        redoStack.clear()
        _uiState.update { it.copy(isEditMode = false, canUndo = false, canRedo = false) }
    }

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

    fun moveToPage(key: String, targetPage: Int) =
        applyLayoutChange { HomeLayoutReducer.moveToPage(it, key, targetPage) }

    fun toggleDock(key: String) = applyLayoutChange { layout ->
        if (layout.isInDock(key)) {
            HomeLayoutReducer.removeFromDock(layout, key)
        } else {
            HomeLayoutReducer.addToDock(layout, key).also { result ->
                if (result == null) _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_dock_full))
            }
        }
    }

    /** Đổi kích thước lưới Home (có Undo/Redo như mọi thay đổi bố cục khác). */
    fun changeGrid(grid: GridSize) = applyLayoutChange { HomeLayoutReducer.changeGrid(it, grid) }

    fun setPageTransition(transition: PageTransition) {
        if (_uiState.value.pageTransition == transition) return
        _uiState.update { it.copy(pageTransition = transition) }
        viewModelScope.launch {
            settingsRepository.setTransition(transition).onFailure {
                _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_save_failed))
            }
        }
    }

    fun removeFromHome(key: String) = applyLayoutChange { HomeLayoutReducer.removeFromHome(it, key) }

    fun addToHome(key: String) = applyLayoutChange { HomeLayoutReducer.addToHome(it, key) }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.layout)
        commit(previous)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.layout)
        commit(next)
    }

    /** Gọi khi vừa mở app từ launcher: bỏ chấm "mới" và tăng số lần mở. */
    fun onAppLaunched(key: String) {
        viewModelScope.launch { usageRepository.markLaunched(key) }
    }

    fun applyWallpaperPreset(preset: WallpaperPreset, screenWidth: Int, screenHeight: Int) {
        viewModelScope.launch {
            onWallpaperResult(wallpaperRepository.applyPreset(preset, screenWidth, screenHeight))
        }
    }

    fun applyWallpaperImage(uri: Uri, screenWidth: Int, screenHeight: Int) {
        viewModelScope.launch {
            onWallpaperResult(wallpaperRepository.applyImage(uri, screenWidth, screenHeight))
        }
    }

    private fun onWallpaperResult(result: Result<Unit>) {
        result
            .onSuccess { _events.tryEmit(LauncherEvent.WallpaperChanged) }
            .onFailure { _events.tryEmit(LauncherEvent.ShowMessage(R.string.launcher_wallpaper_failed)) }
    }

    fun searchApps(query: String): List<LauncherApp> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        return _uiState.value.sortedApps.filter { it.label.contains(text, ignoreCase = true) }
    }

    /** Gợi ý khi ô tìm kiếm trống: app trên Dock rồi tới trang đầu. */
    fun suggestedApps(): List<LauncherApp> {
        val state = _uiState.value
        val firstPage = state.pages.firstOrNull().orEmpty().map { it.app }
        return (state.dock + firstPage).distinctBy { it.key }.take(SUGGESTION_COUNT)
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

    private fun applyLayoutChange(transform: (HomeLayout) -> HomeLayout?) {
        val current = _uiState.value.layout
        val next = transform(current) ?: return
        if (next == current) return
        undoStack.addLast(current)
        if (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        redoStack.clear()
        commit(next)
    }

    private fun commit(layout: HomeLayout) {
        _uiState.update {
            it.copy(layout = layout, canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty()).withLibrary()
        }
        persist(layout)
    }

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

    private companion object {
        const val MAX_HISTORY = 30
        const val SUGGESTION_COUNT = 8
    }
}
