package com.phamthang.launcher.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.view.WindowCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.lifecycleScope
import com.phamthang.launcher.databinding.ActivityLauncherBinding
import com.phamthang.launcher.domain.model.calendar.CalendarState
import com.phamthang.launcher.domain.model.weather.WeatherState
import com.phamthang.launcher.presentation.glass.BlurredWallpaper
import com.phamthang.launcher.presentation.glass.GlassBackdrop
import com.phamthang.launcher.presentation.glass.GlassBackdropHost
import com.phamthang.launcher.presentation.glass.GlassView
import com.phamthang.launcher.presentation.glass.HomeBlurController
import com.phamthang.launcher.presentation.glass.OverlayStyle
import com.phamthang.launcher.domain.model.library.customFolderRef
import com.phamthang.launcher.domain.repository.AppLanguage
import com.phamthang.launcher.platform.locale.localeOf
import com.phamthang.launcher.platform.locale.withLanguage
import com.phamthang.launcher.platform.locale.appLanguageFrom
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.presentation.navigation.LauncherNavigator
import com.phamthang.launcher.presentation.navigation.LauncherTaskState
import com.phamthang.launcher.presentation.home.adapter.HomeCellBinder
import com.phamthang.launcher.presentation.home.adapter.HomePagerAdapter
import com.phamthang.launcher.presentation.home.controller.AppDeleteController
import com.phamthang.launcher.presentation.home.controller.AppIconLoader
import com.phamthang.launcher.presentation.home.controller.AppUninstaller
import com.phamthang.launcher.presentation.home.controller.DefaultLauncherPrompt
import com.phamthang.launcher.presentation.home.controller.ExternalAppLauncher
import com.phamthang.launcher.presentation.home.controller.HomeDragCoordinator
import com.phamthang.launcher.presentation.home.controller.HomeMenus
import com.phamthang.launcher.presentation.home.controller.HomeOptionSheets
import com.phamthang.launcher.presentation.home.controller.HomePagerController
import com.phamthang.launcher.presentation.home.controller.IconMetrics
import com.phamthang.launcher.presentation.home.controller.LauncherOverlays
import com.phamthang.launcher.presentation.home.controller.SearchPillController
import com.phamthang.launcher.presentation.home.controller.SpotlightController
import com.phamthang.launcher.presentation.home.controller.SystemBarsController
import com.phamthang.launcher.presentation.home.controller.SystemEventMonitor
import com.phamthang.launcher.presentation.home.controller.WidgetDataController
import com.phamthang.launcher.presentation.home.dialog.DeleteDialog
import com.phamthang.launcher.presentation.home.dialog.ReadyToTryDialog
import com.phamthang.launcher.presentation.home.homewidget.BatteryInfo
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot
import com.phamthang.launcher.presentation.home.contract.LibraryBox
import com.phamthang.launcher.presentation.home.library.LibraryFolderOverlay
import com.phamthang.launcher.presentation.home.menu.GlassContextMenu
import com.phamthang.launcher.presentation.home.options.GlassOptionSheet
import com.phamthang.launcher.presentation.home.wallpaper.WallpaperPickerPanel
import com.phamthang.launcher.platform.icon.IconProvider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import com.phamthang.launcher.presentation.common.collectLifecycleFlow
import com.phamthang.launcher.presentation.common.titleRes
import com.phamthang.launcher.presentation.home.LauncherViewModel
import com.phamthang.launcher.presentation.home.contract.LauncherHost
import com.phamthang.launcher.presentation.home.state.LauncherEvent
import com.phamthang.launcher.presentation.home.state.LauncherUiState

/**
 * Màn hình chính (HOME) kiểu iOS.
 *
 * Nằm trong module :launcher độc lập, không phụ thuộc quảng cáo hay BaseActivity của app:
 * launcher không được hiện quảng cáo khi mở lại, không chuyển sang màn "mất mạng"
 * và phải luôn hiện hình nền hệ thống.
 *
 * Activity chỉ làm ba việc: tạo và nối các phần lại với nhau, chuyển sự kiện vòng đời,
 * và vẽ màn Home theo [LauncherUiState]. Từng chức năng nằm trong package `ui.controller`:
 * - [HomePagerController], [SearchPillController], [SystemBarsController]: vuốt trang, chấm trang, thanh hệ thống.
 * - [HomeDragCoordinator]: nhấn giữ, kéo thả icon và widget.
 * - [HomeMenus], [HomeOptionSheets], [SpotlightController], [LauncherOverlays]: menu, bảng chọn, tìm kiếm.
 * - [AppDeleteController], [AppUninstaller]: hỏi xoá app, gỡ khỏi màn hình chính hoặc gỡ cài đặt.
 * - [WidgetDataController], [SystemEventMonitor]: quyền và dữ liệu cho widget, giờ, pin.
 * - [ExternalAppLauncher], [DefaultLauncherPrompt]: mở app khác, mời đặt làm mặc định.
 */
@AndroidEntryPoint
class LauncherActivity : AppCompatActivity(), LauncherHost, GlassBackdropHost {

    @Inject
    lateinit var iconProvider: IconProvider

    @Inject
    lateinit var backdrop: GlassBackdrop

    @Inject
    lateinit var navigator: LauncherNavigator

    @Inject
    lateinit var appLanguage: AppLanguage

    @Inject
    lateinit var launcherTaskState: LauncherTaskState

    private lateinit var binding: ActivityLauncherBinding
    private val viewModel: LauncherViewModel by viewModels()

    private lateinit var blurController: HomeBlurController
    private lateinit var cellBinder: HomeCellBinder
    private lateinit var iconLoader: AppIconLoader
    private lateinit var iconMetrics: IconMetrics
    private lateinit var systemBars: SystemBarsController
    private lateinit var systemEvents: SystemEventMonitor
    private lateinit var externalApps: ExternalAppLauncher
    private lateinit var overlays: LauncherOverlays
    private lateinit var pager: HomePagerController
    private lateinit var searchPill: SearchPillController
    private lateinit var widgetData: WidgetDataController
    private lateinit var optionSheets: HomeOptionSheets
    private lateinit var appDelete: AppDeleteController
    private lateinit var menus: HomeMenus
    private lateinit var drag: HomeDragCoordinator
    private lateinit var defaultPrompt: DefaultLauncherPrompt

    /** State đang hiện trên màn hình; null khi còn [LauncherUiState.Loading]. Lúc kéo icon có thể cũ hơn ViewModel. */
    private var currentState: LauncherUiState.Ready? = null
    private var battery = BatteryInfo()

    /** Kiểu icon đang hiện trên màn hình, để biết khi nào phải gắn lại icon. */
    private var shownIconStyle = IconProvider.IconStyle()
    private var pendingPhotoWidgetKey: String? = null
    private var wasStopped = false

    /** Ngôn ngữ mà các chữ trên màn hình này đang dùng. */
    private var shownLanguage = ""

    private val photoPickerLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            val key = pendingPhotoWidgetKey
            pendingPhotoWidgetKey = null
            if (uri != null && key != null) {
                viewModel.setWidgetPhoto(key, uri)
            }
        }

    // region Vòng đời

    /** Hiện chữ theo ngôn ngữ chọn trong app, giống BaseActivity của :app. */
    override fun attachBaseContext(newBase: Context) {
        shownLanguage = appLanguageFrom(newBase).code.value
        super.attachBaseContext(newBase.withLanguage(shownLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launcherTaskState.onLauncherCreated(System.identityHashCode(this), taskId)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityLauncherBinding.inflate(layoutInflater)
        setContentView(binding.root)

        createHomeParts()
        createOverlays()
        createActions()
        setupEditBar()
        setupSelectBar()
        setupBackHandling()
        bindViewModel()
        recreateOnLanguageChange()
    }

    override fun onStart() {
        super.onStart()
        // Widget định dạng ngày giờ theo Locale mặc định, mà hệ thống có thể đặt lại về ngôn ngữ máy.
        localeOf(shownLanguage)?.let(Locale::setDefault)
        systemEvents.start()
    }

    override fun onResume() {
        super.onResume()
        wasStopped = false
        defaultPrompt.schedule()
        refreshIconStyle(iconProvider.currentStyle)
        refreshDynamicIcons()
        viewModel.refreshBadgeAccessStatus()
        viewModel.refreshWidgetData()
        refreshWidgets()
        // Hình nền có thể vừa đổi trong lúc rời launcher: làm lại ảnh nền mờ nếu cần.
        binding.rootLauncher.doOnLayout { refreshBackdrop() }
    }

    override fun onPause() {
        super.onPause()
        defaultPrompt.cancel()
        // Rời launcher giữa chừng (bấm Home, kéo thanh thông báo...): huỷ cử chỉ đang dở để không kẹt trạng thái.
        drag.cancel()
    }

    override fun onStop() {
        super.onStop()
        wasStopped = true
        systemEvents.stop()
    }

    override fun onDestroy() {
        searchPill.release()
        pager.release()
        defaultPrompt.cancel()
        launcherTaskState.onLauncherDestroyed(System.identityHashCode(this))
        super.onDestroy()
    }

    /** Bấm nút Home: giữ nguyên trang khi từ app khác quay về; nếu đang ở sẵn màn Home thì đóng lớp phủ hoặc về trang 0 (giống iOS). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val alreadyOnHome = !wasStopped
        when {
            overlays.dismissTop() -> Unit
            currentState?.isEditMode == true -> viewModel.exitEditMode()
            currentState?.isSelectMode == true -> viewModel.exitSelectMode()
            alreadyOnHome && pager.currentPage != 0 -> pager.showPage(0)
        }
    }

    // endregion

    // region Tạo các phần của màn hình

    /** Phần luôn có trên màn Home: thanh hệ thống, các trang, Dock, viên thuốc Tìm kiếm. */
    private fun createHomeParts() {
        systemBars = SystemBarsController(window, binding, topBar = { topBarFor(currentState) })
        systemBars.attach()
        blurController = HomeBlurController(
            activity = this,
            scope = lifecycleScope,
            content = binding.homeContent,
            underlays = listOf(binding.libraryBackdrop),
            layer = binding.homeBlurLayer,
            backdrop = { backdrop.wallpaper.value },
        )
        iconLoader = AppIconLoader(iconProvider, lifecycleScope)
        shownIconStyle = iconProvider.currentStyle
        iconMetrics = IconMetrics(binding)
        cellBinder = HomeCellBinder(this)
        pager = HomePagerController(
            binding = binding,
            adapter = HomePagerAdapter(this, cellBinder),
            isDragging = { drag.isDragging },
            listener = pagerListener,
        )
        searchPill = SearchPillController(
            binding = binding,
            pager = pager,
            keepDots = { currentState?.isEditMode == true || currentState?.isSelectMode == true || drag.isDragging },
            onSearchClick = { overlays.spotlight.show() },
        )
        systemEvents = SystemEventMonitor(this, systemEventListener)
    }

    /** Các lớp phủ mở đè lên Home. */
    private fun createOverlays() {
        overlays = LauncherOverlays(
            readyDialog = ReadyToTryDialog(binding.rootLauncher),
            deleteDialog = DeleteDialog(binding.rootLauncher),
            contextMenu = GlassContextMenu(binding.rootLauncher),
            wallpaperPicker = WallpaperPickerPanel(binding.rootLauncher, blurController),
            optionSheet = GlassOptionSheet(binding.rootLauncher, blurController),
            libraryFolder = LibraryFolderOverlay(binding.libraryFolder, blurController, this),
            spotlight = SpotlightController(binding, blurController, this),
        )
    }

    /** Các phần xử lý hành động của người dùng: mở app, menu, bảng chọn, kéo thả, lời mời đặt mặc định. */
    private fun createActions() {
        externalApps = ExternalAppLauncher(
            context = this,
            openLauncherSettings = { navigator.openSettings(this) },
            onAppLaunched = viewModel::onAppLaunched,
        )
        widgetData = WidgetDataController(
            activity = this,
            viewModel = viewModel,
            externalApps = externalApps,
            navigator = navigator,
            currentState = { currentState },
            onPickPhoto = ::launchPhotoPicker,
        )
        optionSheets = HomeOptionSheets(
            activity = this,
            binding = binding,
            viewModel = viewModel,
            optionSheet = overlays.optionSheet,
            wallpaperPicker = overlays.wallpaperPicker,
            pager = pager,
            widgetData = widgetData,
            externalApps = externalApps,
            currentState = { currentState },
            widgetSnapshot = { widgetSnapshot },
        )
        appDelete = AppDeleteController(
            context = this,
            dialog = overlays.deleteDialog,
            uninstaller = AppUninstaller(this, onFailed = externalApps::showToast),
            viewModel = viewModel,
            currentState = { currentState },
        )
        menus = HomeMenus(
            context = this,
            contextMenu = overlays.contextMenu,
            sheets = optionSheets,
            widgetData = widgetData,
            externalApps = externalApps,
            appDelete = appDelete,
            navigator = navigator,
            viewModel = viewModel,
            iconProvider = iconProvider,
            currentState = { currentState },
            currentPage = { pager.currentPage },
            onHideApp = ::hideApp,
            onSelectApp = ::startSelecting,
        )
        drag = HomeDragCoordinator(
            binding = binding,
            pager = pager,
            searchPill = searchPill,
            overlays = overlays,
            menus = menus,
            viewModel = viewModel,
            iconProvider = iconProvider,
            currentState = { currentState },
            renderLatest = { force -> (viewModel.uiState.value as? LauncherUiState.Ready)?.let { render(it, force) } },
        )
        defaultPrompt = DefaultLauncherPrompt(
            activity = this,
            root = binding.rootLauncher,
            dialog = overlays.readyDialog,
            externalApps = externalApps,
            canShow = {
                !overlays.isAnyShowing && !drag.isDragging &&
                    currentState?.isEditMode != true && currentState?.isSelectMode != true
            },
        )
    }

    /** Các nút trên thanh chỉnh sửa: Xong, Sửa, Thêm widget. */
    private fun setupEditBar() {
        binding.btnDone.setOnClickListener { viewModel.exitEditMode() }
        binding.btnEdit.setOnClickListener { menus.showEditMenu(it) }
    }

    /** Các nút trên thanh của chế độ chọn: thùng rác và Xong. */
    private fun setupSelectBar() {
        binding.btnSelectDone.setOnClickListener { viewModel.exitSelectMode() }
        binding.btnSelectDelete.setOnClickListener { appDelete.askDeleteSelected() }
    }

    /** Ẩn app; folder và tìm kiếm đang mở giữ danh sách cũ nên đóng lại. */
    private fun hideApp(app: LauncherApp) {
        closeAppLists()
        viewModel.hideApp(app.key)
    }

    /** Vào chế độ chọn và chuyển tới trang chứa [app], vì "Select" cũng có thể được chọn từ Thư viện hoặc tìm kiếm. */
    private fun startSelecting(app: LauncherApp) {
        val state = currentState ?: return
        closeAppLists()
        pager.adapter.exitLibrarySearch()
        val page = state.layout.pageIndexOf(app.key)
        when {
            page >= 0 -> pager.showPage(page)
            // App trên Dock không thuộc trang nào: chỉ cần rời Thư viện.
            !pager.isOnHomePage -> pager.showPage(0)
        }
        viewModel.enterSelectMode(app.key)
    }

    /** Đóng folder Thư viện và tìm kiếm nếu đang mở. */
    private fun closeAppLists() {
        if (overlays.spotlight.isShowing) overlays.spotlight.hide()
        if (overlays.libraryFolder.isShowing) overlays.libraryFolder.dismiss(animate = false)
    }

    /** Nút Back lùi từng bước: lớp phủ, tìm kiếm Thư viện, chế độ sửa hoặc chế độ chọn, rồi về trang đầu. */
    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    overlays.dismissTop() -> Unit
                    pager.adapter.exitLibrarySearch() -> Unit
                    currentState?.isEditMode == true -> viewModel.exitEditMode()
                    currentState?.isSelectMode == true -> viewModel.exitSelectMode()
                    pager.currentPage != 0 -> pager.showPage(0)
                    // Launcher là màn gốc: nút Back không thoát app.
                }
            }
        })
    }

    /**
     * Tạo lại màn Home khi người dùng đổi ngôn ngữ. Launcher vẫn nằm bên dưới màn Setting nên phải nghe cả lúc
     * đang bị che, để khi quay về đã là ngôn ngữ mới.
     */
    private fun recreateOnLanguageChange() {
        lifecycleScope.launch {
            appLanguage.code.first { it != shownLanguage }
            ActivityCompat.recreate(this@LauncherActivity)
        }
    }

    /** Vẽ lại khi state đổi, và xử lý các sự kiện một lần (thông báo, đổi hình nền). */
    private fun bindViewModel() {
        collectLifecycleFlow(backdrop.wallpaper) { GlassView.invalidateAll(binding.root) }
        collectLifecycleFlow(iconProvider.styles, action = ::refreshIconStyle)
        collectLifecycleFlow(viewModel.uiState) { state ->
            // Đang kéo icon thì chưa vẽ; lúc thả HomeDragCoordinator sẽ vẽ lại theo state mới nhất.
            if (!drag.isDragging) render(state)
        }
        collectLifecycleFlow(viewModel.events) { event ->
            when (event) {
                is LauncherEvent.ShowMessage -> externalApps.showToast(event.messageRes)
                LauncherEvent.WallpaperChanged -> refreshBackdrop()
            }
        }
    }

    // endregion

    // region Vẽ màn Home

    /**
     * Vẽ màn Home theo [state]. Chỉ vẽ lại phần có thay đổi so với lần trước, vì gắn lại cả trang khá tốn.
     *
     * @param force true để gắn lại trang và Dock dù state không đổi (ví dụ vừa đổi cỡ icon hoặc vừa thả icon).
     */
    private fun render(state: LauncherUiState, force: Boolean = false) {
        when (state) {
            LauncherUiState.Loading -> return
            is LauncherUiState.Ready -> renderReady(state, force)
        }
    }

    private fun renderReady(state: LauncherUiState.Ready, force: Boolean = false) {
        val previous = currentState
        currentState = state

        systemBars.applyTopBar(topBarFor(state))
        systemBars.setNavigationHidden(state.settings.hideNavigation)

        val modeChanged = previous == null ||
            previous.isEditMode != state.isEditMode ||
            previous.isSelectMode != state.isSelectMode
        val gridChanged = previous == null || previous.layout.grid != state.layout.grid
        val labelsChanged = previous == null || hasLabelStyleChanged(previous.settings, state.settings)
        if (gridChanged || labelsChanged) iconMetrics.update(state.layout.grid, state.settings)
        pager.setTransition(state.settings.transition)
        if (previous == null || previous.sortedApps != state.sortedApps) iconLoader.preload(state, pager.currentPage)

        val styleChanged = force || modeChanged || gridChanged || labelsChanged
        val badgesChanged = previous == null || previous.badgeCounts != state.badgeCounts
        if (styleChanged || previous == null || hasPageContentChanged(previous, state)) {
            val hadHomePages = pager.adapter.homePageCount > 0
            val homePages = state.homePages
            pager.adapter.submit(homePages, state.layout.grid)
            if (!hadHomePages && homePages.isNotEmpty()) {
                val target = state.lastHomePage.coerceIn(0, pager.adapter.itemCount - 1)
                pager.showPage(target, smooth = false)
                binding.vpPages.post { pager.showPage(target, smooth = false) }
            }
        } else {
            if (
                previous.weather != state.weather ||
                previous.calendar != state.calendar ||
                previous.suggestedApps != state.suggestedApps ||
                previous.widgetPhotoUris != state.widgetPhotoUris
            ) {
                refreshWidgets()
            }
            if (badgesChanged) {
                refreshPageBadges()
            }
        }
        if (modeChanged || previous == null || previous.selectedKeys != state.selectedKeys || previous.layout != state.layout) {
            renderSelection(state)
        }
        if (previous == null || previous.placeSearch != state.placeSearch) widgetData.onPlaceSearchChanged(state.placeSearch)
        if (styleChanged || previous == null || previous.dock != state.dock) {
            cellBinder.bindDock(binding.dockCells, state.dock)
        } else if (badgesChanged) {
            cellBinder.refreshBadges(binding.dockCells, selectable = false)
        }
        searchPill.render()
    }

    /** Vẽ các ô chọn trên trang đang hiển thị; chưa chọn gì thì nút thùng rác mờ đi và không bấm được. */
    private fun renderSelection(state: LauncherUiState.Ready) {
        pager.adapter.forEachAttachedPage { _, cellLayout -> cellBinder.refreshSelection(cellLayout) }
        val canDelete = state.selectedOnHome.isNotEmpty()
        binding.btnSelectDelete.isEnabled = canDelete
        binding.btnSelectDelete.alpha = if (canDelete) 1f else DISABLED_ALPHA
    }

    /** Thanh ở mép trên ứng với chế độ hiện tại của màn Home. */
    private fun topBarFor(state: LauncherUiState.Ready?): SystemBarsController.TopBar = when {
        state?.isSelectMode == true -> SystemBarsController.TopBar.SELECT
        state?.isEditMode == true -> SystemBarsController.TopBar.EDIT
        else -> SystemBarsController.TopBar.STATUS
    }

    /** Cách hiện tên app (ẩn hay hiện, cỡ chữ) có khác lần vẽ trước không. */
    private fun hasLabelStyleChanged(previous: LauncherSettings, settings: LauncherSettings): Boolean =
        previous.hideAppName != settings.hideAppName ||
            previous.flexibleTextSize != settings.flexibleTextSize ||
            previous.textSizePercent != settings.textSizePercent

    /** Nội dung các trang (kể cả Thư viện) có khác lần vẽ trước không. */
    private fun hasPageContentChanged(previous: LauncherUiState.Ready, state: LauncherUiState.Ready): Boolean =
        previous.newAppKeys != state.newAppKeys ||
            previous.widgetThemes != state.widgetThemes ||
            previous.layout.pages != state.layout.pages ||
            (previous.apps != state.apps && previous.pages != state.pages) ||
            previous.sortedApps != state.sortedApps ||
            previous.libraryGroups != state.libraryGroups

    /** Vẽ lại nội dung widget trên các trang đang hiển thị (trang khác sẽ được vẽ khi gắn lại). */
    private fun refreshWidgets() {
        val snapshot = widgetSnapshot
        pager.adapter.forEachAttachedPage { _, cellLayout -> cellBinder.refreshWidgets(cellLayout, snapshot) }
    }

    /** Vẽ lại badge thông báo trên các trang Home đang hiển thị. */
    private fun refreshPageBadges() {
        pager.adapter.forEachAttachedPage { _, cellLayout ->
            cellBinder.refreshBadges(cellLayout, selectable = currentState?.isSelectMode == true)
        }
    }

    /** Icon Lịch đổi theo ngày: sang ngày mới thì vẽ lại. */
    private fun refreshDynamicIcons() {
        if (iconProvider.refreshDynamicIcons() && !drag.isDragging) {
            currentState?.let { renderReady(it, force = true) }
        }
    }

    /** Vẽ lại icon khi vừa đổi bộ icon của theme hoặc icon riêng của một app. */
    private fun refreshIconStyle(style: IconProvider.IconStyle) {
        if (style == shownIconStyle) return
        shownIconStyle = style
        val state = currentState ?: return
        iconLoader.preload(state, pager.currentPage)
        if (!drag.isDragging) renderReady(state, force = true)
    }

    /** Làm lại ảnh nền mờ cho các lớp kính theo hình nền hiện tại. */
    private fun refreshBackdrop() {
        lifecycleScope.launch { backdrop.refresh(binding.rootLauncher.width, binding.rootLauncher.height) }
    }

    // endregion
    // region Nghe sự kiện từ trang và hệ thống

    private val pagerListener = object : HomePagerController.Listener {
        override fun onPageSelected() {
            if (pager.adapter.homePageCount > 0) {
                viewModel.onHomePageSelected(pager.currentPage)
            }
            searchPill.render()
        }

        override fun onScrollStateChanged(idle: Boolean) {
            if (idle) drag.onPageSettled()
            searchPill.onScrollStateChanged(idle)
        }

        override fun onPageAreaResized() {
            val state = currentState ?: return
            if (iconMetrics.update(state.layout.grid, state.settings) && !drag.isDragging) {
                binding.vpPages.post { currentState?.let { renderReady(it, force = true) } }
            }
        }
    }

    private val systemEventListener = object : SystemEventMonitor.Listener {
        override fun onDateChanged() = refreshDynamicIcons()

        override fun onTimeChanged(shouldReloadData: Boolean) {
            refreshWidgets()
            if (shouldReloadData) viewModel.refreshWidgetData()
        }

        override fun onBatteryChanged(battery: BatteryInfo) {
            if (battery == this@LauncherActivity.battery) return
            this@LauncherActivity.battery = battery
            refreshWidgets()
        }
    }

    // endregion
    // region LauncherHost: phục vụ các adapter và ô trên lưới

    override val isEditMode: Boolean get() = currentState?.isEditMode == true

    override val isSelectMode: Boolean get() = currentState?.isSelectMode == true

    override fun isSelected(key: String): Boolean = currentState?.selectedKeys?.contains(key) == true

    override val hiddenKey: String? get() = drag.hiddenKey

    override val pageIconSize: Int get() = iconMetrics.iconSize

    override val pageLabelSize: Float get() = iconMetrics.labelSize

    override val showPageLabels: Boolean get() = currentState?.settings?.hideAppName != true

    override val widgetSnapshot: WidgetSnapshot
        get() {
            val state = currentState
            return WidgetSnapshot(
                nowMillis = System.currentTimeMillis(),
                battery = battery,
                weather = state?.weather ?: WeatherState(),
                calendar = state?.calendar ?: CalendarState(),
                suggestedApps = state?.suggestedApps.orEmpty(),
                photoUris = state?.widgetPhotoUris.orEmpty(),
                onLaunchApp = { app, anchor ->
                    viewModel.recordAppLaunch(app.key)
                    externalApps.launchApp(app, anchor)
                },
                widgetThemes = state?.widgetThemes.orEmpty(),
                bindIcon = ::bindIcon,
                hasIconPack = !iconProvider.currentStyle.isOriginal,
            )
        }

    override val glassBackdrop: BlurredWallpaper? get() = backdrop.wallpaper.value

    override fun bindIcon(imageView: ImageView, app: LauncherApp) = iconLoader.bind(imageView, app)

    override fun isNewApp(key: String): Boolean = currentState?.newAppKeys?.contains(key) == true

    override fun badgeCount(packageName: String): Int = currentState?.badgeCounts?.get(packageName) ?: 0

    override fun onAppClick(app: LauncherApp, anchor: View) {
        val state = currentState ?: return
        // Ở chế độ chọn, trang Thư viện vẫn dùng như thường vì ở đó không có ô chọn; Dock thì bỏ qua.
        if (state.isSelectMode && pager.isOnHomePage) {
            viewModel.toggleSelected(app.key)
            return
        }
        if (state.isEditMode) {
            menus.showAppMenu(app, anchor)
            return
        }
        viewModel.recordAppLaunch(app.key)
        externalApps.launchApp(app, anchor)
        closeAppLists()
    }

    private fun launchPhotoPicker(widgetKey: String) {
        pendingPhotoWidgetKey = widgetKey
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    override fun onAppLongClick(app: LauncherApp, anchor: View) = menus.showAppMenu(app, anchor)

    override fun onRemoveBadgeClick(app: LauncherApp) = appDelete.askDelete(app)

    override fun onWidgetClick(widget: HomeWidget, anchor: View) {
        val state = currentState ?: return
        when {
            state.isSelectMode -> viewModel.toggleSelected(widget.key)
            state.isEditMode -> menus.showWidgetMenu(widget, anchor)
            else -> widgetData.open(widget)
        }
    }

    override fun onWidgetRemoveClick(widget: HomeWidget) = viewModel.removeWidget(widget.key)

    override fun searchLibraryApps(query: String): List<LauncherApp> =
        if (query.isBlank()) currentState?.sortedApps.orEmpty() else viewModel.searchApps(query)

    override fun buildLibraryBoxes(): List<LibraryBox> = currentState?.libraryGroups.orEmpty().map { group ->
        LibraryBox(
            id = group.customFolderId?.let(::customFolderRef) ?: group.category.name,
            title = group.customTitle ?: getString(group.category.titleRes),
            apps = group.apps,
        )
    }

    override fun onLibraryBoxClick(box: LibraryBox, anchor: View) {
        if (overlays.contextMenu.isShowing) return
        overlays.libraryFolder.show(
            box = box,
            anchor = anchor,
            backdropAlpha = OverlayStyle.scrimBackdropAlpha(blurController),
            topInset = systemBars.topInset,
            bottomInset = systemBars.bottomInset,
        )
    }

    // endregion

    private companion object {
        const val DISABLED_ALPHA = 0.5f
    }
}
