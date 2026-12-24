package com.phamthang.base.ui.feature.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.domain.repository.CustomAppIconRepository
import com.phamthang.launcher.domain.model.theme.AppliedThemeState
import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.domain.repository.ThemeCatalogRepository
import com.phamthang.launcher.domain.model.theme.ThemeCatalog
import com.phamthang.launcher.domain.model.theme.ThemeItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Tải danh mục theme một lần rồi chia cho 4 tab; mỗi tab nhớ riêng category đang chọn. */
@HiltViewModel
class ThemeMainVM @Inject constructor(
    private val catalogRepository: ThemeCatalogRepository,
    private val themeRepository: LauncherThemeRepository,
    private val customAppIconRepository: CustomAppIconRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ThemeMainUiState())
    val uiState: StateFlow<ThemeMainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ThemeMainEvent>()
    val events: SharedFlow<ThemeMainEvent> = _events.asSharedFlow()

    private var selectedTab: ThemeTab = ThemeTab.THEME

    /** Tab chưa có trong map là đang ở "All". */
    private val selectedCategoryIds = mutableMapOf<ThemeTab, String>()

    /** Null khi chưa tải được lần nào. */
    private var catalog: ThemeCatalog? = null
    private var isLoading = false

    private var appliedState: AppliedThemeState = themeRepository.state.value

    init {
        viewModelScope.launch {
            themeRepository.state.collect { state ->
                appliedState = state
                emitUiState()
            }
        }
        loadCatalog(forceRefresh = false)
    }

    fun selectTab(tab: ThemeTab) {
        if (selectedTab == tab) return
        selectedTab = tab
        emitUiState()
    }

    /** [categoryId] null là chọn "All". */
    fun selectCategory(categoryId: String?) {
        if (selectedCategoryIds[selectedTab] == categoryId) return
        if (categoryId == null) {
            selectedCategoryIds.remove(selectedTab)
        } else {
            selectedCategoryIds[selectedTab] = categoryId
        }
        emitUiState()
    }

    /** Tải lại từ server, áp dụng cho cả 4 tab. */
    fun retry() {
        loadCatalog(forceRefresh = true)
    }

    /** Đưa mọi app về icon gốc: bỏ cả bộ icon của theme lẫn icon tự chọn cho từng app. */
    fun resetIcons() {
        if (_uiState.value.isResettingIcons) return
        _uiState.update { it.copy(isResettingIcons = true) }
        viewModelScope.launch {
            val result = customAppIconRepository.resetAll()
                .mapCatching { themeRepository.resetIconPack().getOrThrow() }
            _uiState.update { it.copy(isResettingIcons = false) }
            if (result.isSuccess) {
                _events.emit(ThemeMainEvent.IconsResetSuccess)
            } else {
                _events.emit(ThemeMainEvent.ActionFailed)
            }
        }
    }

    private fun loadCatalog(forceRefresh: Boolean) {
        if (isLoading) return
        isLoading = true
        emitUiState()
        viewModelScope.launch {
            catalogRepository.getCatalog(forceRefresh).onSuccess { catalog = it }
            isLoading = false
            emitUiState()
        }
    }

    private fun emitUiState() {
        val tab = selectedTab
        val tabThemes = catalog?.themes.orEmpty().filter { it.isIn(tab) }
        // Category không có theme nào ở tab này thì không hiện, để không bấm vào danh sách trống.
        val categories = catalog?.categories.orEmpty().filter { category ->
            tabThemes.any { it.categoryId == category.id }
        }
        val categoryId = selectedCategoryIds[tab]?.takeIf { id -> categories.any { it.id == id } }
        _uiState.update {
            it.copy(
                selectedTab = tab,
                categories = categories,
                selectedCategoryId = categoryId,
                contentState = buildContentState(tab, tabThemes, categoryId),
                showResetIconAction = tab == ThemeTab.ICONS
            )
        }
    }

    private fun buildContentState(
        tab: ThemeTab,
        tabThemes: List<ThemeItem>,
        categoryId: String?
    ): ThemeContentState {
        if (isLoading) return ThemeContentState.Loading
        if (catalog == null) {
            // Chưa có gì từ server: vẫn cho dùng theme có sẵn, kèm báo lỗi và nút thử lại.
            val bundled = BundledTheme.item.takeIf { it.isIn(tab) } ?: return ThemeContentState.Error
            return ThemeContentState.Content(listOf(bundled.toEntry(tab), ThemeGridEntry.LoadError(tab)))
        }
        val shown = if (categoryId == null) tabThemes else tabThemes.filter { it.categoryId == categoryId }
        return if (shown.isEmpty()) {
            ThemeContentState.Empty
        } else {
            ThemeContentState.Content(shown.map { it.toEntry(tab) })
        }
    }

    /** Theme thiếu phần nào thì không xuất hiện ở tab của phần đó. */
    private fun ThemeItem.isIn(tab: ThemeTab): Boolean = when (tab) {
        ThemeTab.THEME -> true
        ThemeTab.ICONS -> iconPack != null
        ThemeTab.WALLPAPER -> wallpaper != null
        ThemeTab.WIDGETS -> widgetSet != null
    }

    private fun ThemeItem.toEntry(tab: ThemeTab): ThemeGridEntry = when (tab) {
        ThemeTab.THEME -> ThemeGridEntry.Theme(this, isInUse = id == appliedState.activeThemeId)
        ThemeTab.ICONS -> ThemeGridEntry.IconPack(
            theme = this,
            isInUse = BundledTheme.iconPackIdOf(id) == appliedState.activeIconPackId
        )
        ThemeTab.WALLPAPER -> ThemeGridEntry.Wallpaper(this, isInUse = id == appliedState.activeWallpaperId)
        ThemeTab.WIDGETS -> ThemeGridEntry.WidgetSet(this)
    }
}
