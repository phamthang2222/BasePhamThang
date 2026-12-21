package com.phamthang.launcher.ui

import android.Manifest
import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.children
import androidx.core.view.doOnLayout
import androidx.core.view.drawToBitmap
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ActivityLauncherBinding
import com.phamthang.launcher.glass.BlurredWallpaper
import com.phamthang.launcher.glass.GlassBackdrop
import com.phamthang.launcher.glass.GlassBackdropHost
import com.phamthang.launcher.glass.GlassView
import com.phamthang.launcher.glass.HomeBlurController
import com.phamthang.launcher.model.DropTarget
import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.model.HomeWidget
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.model.LibraryCategory
import com.phamthang.launcher.model.PageTransition
import com.phamthang.launcher.model.WidgetKind
import com.phamthang.launcher.model.WidgetSize
import com.phamthang.launcher.ui.adapter.AppIconAdapter
import com.phamthang.launcher.ui.adapter.HomeCellBinder
import com.phamthang.launcher.ui.adapter.HomePagerAdapter
import com.phamthang.launcher.ui.drag.DragController
import com.phamthang.launcher.ui.drag.DragHost
import com.phamthang.launcher.ui.drag.DragSource
import com.phamthang.launcher.ui.homewidget.BatteryInfo
import com.phamthang.launcher.ui.homewidget.HomeWidgetViews
import com.phamthang.launcher.ui.homewidget.WeatherPlaceDialog
import com.phamthang.launcher.ui.homewidget.WidgetSnapshot
import com.phamthang.launcher.ui.library.LibraryFolderOverlay
import com.phamthang.launcher.ui.dialog.ReadyToTryDialog
import com.phamthang.launcher.ui.menu.GlassContextMenu
import com.phamthang.launcher.ui.motion.LauncherMotion
import com.phamthang.launcher.ui.motion.PageTransitions
import com.phamthang.launcher.ui.options.GlassOptionSheet
import com.phamthang.launcher.ui.options.GridPreviewView
import com.phamthang.launcher.ui.options.TransitionPreviewView
import com.phamthang.launcher.ui.wallpaper.WallpaperPickerPanel
import com.phamthang.launcher.ui.widget.CellLayout
import com.phamthang.launcher.utils.DefaultLauncherHelper
import com.phamthang.launcher.utils.IconProvider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Màn hình chính (HOME) kiểu iOS.
 *
 * Nằm trong module :launcher độc lập, không phụ thuộc quảng cáo hay BaseActivity của app:
 * launcher không được hiện quảng cáo khi mở lại, không chuyển sang màn "mất mạng"
 * và phải luôn hiện hình nền hệ thống.
 *
 * Giai đoạn 2: Dock, viên thuốc Tìm kiếm, banner và menu nhấn giữ dùng kính mờ ([GlassView]).
 * Thư viện ứng dụng: các box kính trên nền mờ đậm, Dock ẩn khi vào Thư viện, chạm box mở folder.
 */
@AndroidEntryPoint
class LauncherActivity : AppCompatActivity(), LauncherHost, DragHost, GlassBackdropHost {

    @Inject
    lateinit var iconProvider: IconProvider

    @Inject
    lateinit var backdrop: GlassBackdrop

    private lateinit var binding: ActivityLauncherBinding
    private val viewModel: LauncherViewModel by viewModels()

    private lateinit var pagerAdapter: HomePagerAdapter
    private lateinit var cellBinder: HomeCellBinder
    private lateinit var spotlightAdapter: AppIconAdapter
    private lateinit var dragController: DragController
    private lateinit var blurController: HomeBlurController
    private lateinit var contextMenu: GlassContextMenu
    private lateinit var wallpaperPicker: WallpaperPickerPanel
    private lateinit var readyDialog: ReadyToTryDialog
    private lateinit var libraryFolder: LibraryFolderOverlay
    private lateinit var optionSheet: GlassOptionSheet
    private var currentState = LauncherUiState()
    private var pendingState: LauncherUiState? = null
    private var preloadJob: Job? = null

    /** 0 = đang ở trang Home, 1 = đang ở Thư viện; ở giữa khi đang vuốt. */
    private var libraryProgress = -1f
    private var systemBarTop = 0

    /** Lề trái/phải/dưới của thanh hệ thống, và chiều cao thanh trạng thái kể cả khi đang ẩn. */
    private var systemBarLeft = 0
    private var systemBarRight = 0
    private var statusBarHeight = 0
    private var cutoutLeft = 0
    private var cutoutRight = 0

    /** Chế độ của thanh trên cùng đang áp dụng: null = chưa áp dụng lần nào. */
    private var editChromeShown: Boolean? = null
    private var systemBarBottom = 0

    /** Trạng thái cuộn của ViewPager2: chỉ nhận nhấn giữ / tính chỗ thả khi trang đã đứng yên. */
    private var pagerScrollState = ViewPager2.SCROLL_STATE_IDLE

    /** Đang vuốt với hiệu ứng 3D/alpha: các trang được vẽ qua hardware layer để GPU chỉ biến đổi một ảnh có sẵn. */
    private var pageLayersEnabled = false

    /** Toạ độ ngón tay gần nhất khi kéo icon, để tính lại chỗ thả sau khi trang dừng trượt. */
    private var lastDragX = Float.NaN
    private var lastDragY = Float.NaN

    /** Đang vuốt trang (hoặc vừa vuốt xong): viên thuốc hiện chấm trang thay cho chữ Tìm kiếm. */
    private var pagerScrolling = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val showSearchPillRunnable = Runnable {
        pagerScrolling = false
        renderSearchPill()
    }

    /** Sang ngày mới khi đang mở launcher: vẽ lại icon Lịch. */
    private val dateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshDynamicIcons()
    }

    /** Mỗi phút (và khi đổi giờ, múi giờ): vẽ lại đồng hồ; đầu mỗi 15 phút tải lại lịch, thời tiết nếu đã cũ. */
    private val timeTickReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshWidgets()
            val minute = java.util.Calendar.getInstance().get(java.util.Calendar.MINUTE)
            if (intent.action != Intent.ACTION_TIME_TICK || minute % WIDGET_DATA_REFRESH_MINUTES == 0) {
                viewModel.refreshWidgetData()
            }
        }
    }

    /** Pin thay đổi: cập nhật widget Pin. */
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onBatteryChanged(intent)
    }

    private var battery = BatteryInfo()
    private var weatherPlaceDialog: WeatherPlaceDialog? = null

    /** Ô của widget đang kéo mà ngón tay chạm vào (so với góc trên trái widget), để widget không nhảy khi kéo. */
    private var widgetDragOffset: Pair<Int, Int>? = null

    /** Đang kéo icon: tạm dừng vẽ lại lưới theo state để không phá phần xem trước. */
    private var isDragging = false
    private var dragKey: String? = null
    private var lastDropTarget: DropTarget? = null

    override var hiddenKey: String? = null

    override var pageIconSize: Int = 0
        private set
    override var pageLabelSize: Float = 0f
        private set

    /** Chạy thử hiệu ứng vừa chọn: sang trang sau rồi quay lại. */
    private val transitionPreviewBack = Runnable {
        if (!isDragging) binding.vpPages.setCurrentItem(transitionPreviewFrom, true)
    }
    private var transitionPreviewFrom = 0

    /** Vừa quay về từ hộp thoại đặt mặc định: không mời lại ngay ở onResume ngay sau đó. */
    private var skipNextDefaultPrompt = false

    /** Hiện "Ready to try it out?" sau khi Home đã vẽ xong, để lớp kính chụp được màn hình. */
    private val showDefaultPromptRunnable = Runnable { maybeShowDefaultPrompt() }

    private val roleRequestLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { skipNextDefaultPrompt = true }

    /** Quyền vị trí gần đúng cho widget Thời tiết. */
    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                viewModel.setWeatherPlace(null)
            } else {
                showToast(R.string.launcher_weather_location_denied)
            }
        }

    /** Quyền đọc lịch cho widget Lịch. */
    private val calendarPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshCalendar() }

    /** Photo Picker hệ thống: không cần quyền đọc ảnh. */
    private val pickWallpaperPhoto =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                viewModel.applyWallpaperImage(uri, binding.rootLauncher.width, binding.rootLauncher.height)
            }
        }

    override val isEditMode: Boolean get() = currentState.isEditMode

    override val widgetSnapshot: WidgetSnapshot
        get() = WidgetSnapshot(System.currentTimeMillis(), battery, currentState.weather, currentState.calendar)

    override val glassBackdrop: BlurredWallpaper? get() = backdrop.wallpaper.value

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityLauncherBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets()
        blurController = HomeBlurController(
            activity = this,
            scope = lifecycleScope,
            content = binding.homeContent,
            underlays = listOf(binding.libraryBackdrop),
            layer = binding.homeBlurLayer,
            backdrop = { backdrop.wallpaper.value },
        )
        contextMenu = GlassContextMenu(binding.rootLauncher, blurController)
        wallpaperPicker = WallpaperPickerPanel(binding.rootLauncher, blurController)
        readyDialog = ReadyToTryDialog(binding.rootLauncher, blurController)
        libraryFolder = LibraryFolderOverlay(binding.libraryFolder, blurController, this)
        optionSheet = GlassOptionSheet(binding.rootLauncher, blurController)
        pageIconSize = resources.getDimensionPixelSize(R.dimen.launcher_icon_size)
        pageLabelSize = resources.getDimension(R.dimen.launcher_label_size)
        cellBinder = HomeCellBinder(this)
        setupPager()
        setupDock()
        setupLibraryBackdrop()
        setupDrag()
        setupEditBar()
        setupSpotlight()
        setupBackHandling()
        bindViewModel()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(this, dateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        val tickFilter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(this, timeTickReceiver, tickFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        // ACTION_BATTERY_CHANGED là broadcast "dính": đăng ký xong nhận ngay giá trị hiện tại.
        ContextCompat.registerReceiver(
            this,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )?.let { onBatteryChanged(it) }
    }

    override fun onResume() {
        super.onResume()
        scheduleDefaultPrompt()
        refreshDynamicIcons()
        viewModel.refreshWidgetData()
        refreshWidgets()
        // Hình nền có thể vừa đổi trong lúc rời launcher: làm lại ảnh nền mờ nếu cần.
        binding.rootLauncher.doOnLayout { root ->
            lifecycleScope.launch { backdrop.refresh(root.width, root.height) }
        }
    }

    override fun onPause() {
        super.onPause()
        mainHandler.removeCallbacks(showDefaultPromptRunnable)
        // Rời launcher giữa chừng (bấm Home, kéo thanh thông báo...): huỷ cử chỉ đang dở để không kẹt trạng thái.
        if (::dragController.isInitialized) dragController.cancel()
    }

    override fun onStop() {
        super.onStop()
        runCatching { unregisterReceiver(dateReceiver) }
        runCatching { unregisterReceiver(timeTickReceiver) }
        runCatching { unregisterReceiver(batteryReceiver) }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(showSearchPillRunnable)
        mainHandler.removeCallbacks(transitionPreviewBack)
        mainHandler.removeCallbacks(showDefaultPromptRunnable)
        super.onDestroy()
    }

    /** Bấm nút Home khi đang ở launcher: đóng tìm kiếm, thoát chế độ sửa hoặc về trang đầu (giống iOS). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        when {
            readyDialog.isShowing -> readyDialog.dismiss()
            contextMenu.isShowing -> contextMenu.dismiss()
            wallpaperPicker.isShowing -> wallpaperPicker.dismiss()
            optionSheet.isShowing -> optionSheet.dismiss()
            libraryFolder.isShowing -> libraryFolder.dismiss()
            binding.spotlightOverlay.isVisible -> hideSpotlight()
            currentState.isEditMode -> viewModel.exitEditMode()
            else -> binding.vpPages.setCurrentItem(0, true)
        }
    }

    // region Setup

    private fun applyWindowInsets() {
        // Ẩn thanh trạng thái ở chế độ sửa thì cửa sổ vẫn vẽ cả vùng tai thỏ, không bị dời xuống.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLauncher) { _, insets ->
            // Lấy kích thước thanh hệ thống kể cả khi đang ẩn: ẩn/hiện thanh trạng thái không làm trang nhảy.
            val bars = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            statusBarHeight = maxOf(
                insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars()).top,
                cutout.top,
            )
            systemBarTop = maxOf(bars.top, cutout.top)
            systemBarBottom = bars.bottom
            systemBarLeft = bars.left
            systemBarRight = bars.right
            cutoutLeft = cutout.left
            cutoutRight = cutout.right
            binding.spotlightOverlay.setPadding(
                binding.spotlightOverlay.paddingLeft,
                systemBarTop,
                binding.spotlightOverlay.paddingRight,
                bars.bottom,
            )
            applyTopChrome(currentState.isEditMode, force = true)
            insets
        }
    }

    /**
     * Chế độ sửa: ẩn thanh trạng thái, thanh chỉnh sửa nằm đúng chỗ đó (vuốt từ mép trên vẫn kéo thanh trạng thái ra tạm).
     * Chế độ thường: ẩn thanh chỉnh sửa, hiện lại thanh trạng thái.
     * Phần trên của trang chỉ đổi khi thanh chỉnh sửa cao hơn thanh trạng thái, nên lưới gần như không nhảy.
     */
    private fun applyTopChrome(editing: Boolean, force: Boolean = false) {
        if (!force && editChromeShown == editing) return
        val changed = editChromeShown != editing
        editChromeShown = editing
        val controller = WindowCompat.getInsetsController(window, binding.rootLauncher)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (editing) controller.hide(WindowInsetsCompat.Type.statusBars())
        else controller.show(WindowInsetsCompat.Type.statusBars())

        val editBar = binding.editBar
        val barHeight = maxOf(statusBarHeight, resources.getDimensionPixelSize(R.dimen.launcher_edit_bar_min_height))
        val params = editBar.layoutParams
        if (params.height != barHeight) {
            params.height = barHeight
            editBar.layoutParams = params
        }
        val sidePadding = resources.getDimensionPixelSize(R.dimen.launcher_edit_bar_side_padding)
        editBar.setPadding(
            sidePadding + maxOf(systemBarLeft, cutoutLeft),
            0,
            sidePadding + maxOf(systemBarRight, cutoutRight),
            0,
        )
        val top = if (editing) barHeight else systemBarTop
        binding.homeContent.setPadding(systemBarLeft, top, systemBarRight, systemBarBottom)

        if (!changed) return
        editBar.animate().cancel()
        if (editing) {
            editBar.alpha = 0f
            editBar.visibility = View.VISIBLE
            editBar.animate().alpha(1f).setDuration(LauncherMotion.FADE_MS).start()
        } else {
            editBar.visibility = View.GONE
        }
    }

    private fun setupPager() {
        pagerAdapter = HomePagerAdapter(this, cellBinder)
        binding.vpPages.adapter = pagerAdapter
        binding.vpPages.offscreenPageLimit = 1
        // Gắn lại trang ngay trên view cũ, không có hiệu ứng thay thế.
        (binding.vpPages.getChildAt(0) as? RecyclerView)?.itemAnimator = null
        binding.vpPages.setPageTransformer(pageTransformer(PageTransition.DEFAULT))
        // Kích thước vùng trang đổi (lần đầu, hoặc khi Dock đổi cao): tính lại cỡ icon theo lưới.
        binding.vpPages.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop && updateIconMetrics(currentState.layout.grid) && !isDragging) {
                binding.vpPages.post { render(currentState, force = true) }
            }
        }
        binding.vpPages.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = renderPageIndicator()

            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) =
                updateLibraryProgress(position, positionOffset)

            override fun onPageScrollStateChanged(state: Int) {
                pagerScrollState = state
                setPageLayersEnabled(state != ViewPager2.SCROLL_STATE_IDLE && currentState.pageTransition != PageTransition.SLIDE)
                // Kéo icon sang trang khác: trang vừa dừng hẳn thì mới tính lại chỗ thả.
                if (state == ViewPager2.SCROLL_STATE_IDLE && isDragging && !lastDragX.isNaN()) {
                    onDragMoved(lastDragX, lastDragY)
                }
                mainHandler.removeCallbacks(showSearchPillRunnable)
                if (state == ViewPager2.SCROLL_STATE_IDLE) {
                    mainHandler.postDelayed(showSearchPillRunnable, PILL_DOTS_HOLD_MS)
                } else {
                    pagerScrolling = true
                    renderSearchPill()
                }
            }
        })
        binding.searchPill.setOnClickListener { if (!binding.pageIndicator.isVisible) showSpotlight() }
    }

    /** Hiệu ứng chuyển trang; trong lúc vuốt thì bật hardware layer cho trang (xem [setPageLayersEnabled]). */
    private fun pageTransformer(transition: PageTransition) = ViewPager2.PageTransformer { page, position ->
        PageTransitions.apply(transition, page, position)
        if (pageLayersEnabled && page.layerType != View.LAYER_TYPE_HARDWARE) {
            page.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
    }

    /**
     * Cube, depth, zoom, stack xoay/thu nhỏ/làm mờ cả trang: không có layer thì mỗi khung hình phải vẽ lại
     * mọi icon (và vẽ qua bộ đệm phụ khi đổi alpha). Bật layer chỉ khi đang vuốt rồi tắt ngay để đỡ tốn bộ nhớ.
     */
    private fun setPageLayersEnabled(enabled: Boolean) {
        if (enabled == pageLayersEnabled) return
        pageLayersEnabled = enabled
        val recycler = binding.vpPages.getChildAt(0) as? RecyclerView ?: return
        val type = if (enabled) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE
        recycler.children.forEach { page -> if (page.layerType != type) page.setLayerType(type, null) }
    }

    private fun setupDock() {
        binding.dockCells.configure(columns = HomeLayout.DOCK_SIZE, rows = 1)
        // Dock nằm đè lên trang: chừa đáy trang Home đúng bằng chiều cao Dock để icon không bị che.
        binding.dockArea.addOnLayoutChangeListener { view, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) {
                pagerAdapter.setPageBottomInset(view.height)
                applyLibraryProgress(libraryProgress.coerceAtLeast(0f), force = true)
                if (updateIconMetrics(currentState.layout.grid) && !isDragging) {
                    view.post { render(currentState, force = true) }
                }
            }
        }
    }

    /**
     * Nền Thư viện vẽ bản hình nền mờ đậm đã làm sẵn (glassStrongBackdrop), không dùng RenderEffect
     * vì blur toàn màn hình ở mỗi khung hình khi vuốt sang Thư viện rất lag.
     */
    private fun setupLibraryBackdrop() {
        applyLibraryProgress(0f)
    }

    private fun updateLibraryProgress(position: Int, offset: Float) {
        val libraryIndex = pagerAdapter.homePageCount
        val progress = when {
            position >= libraryIndex -> 1f
            position == libraryIndex - 1 -> offset
            else -> 0f
        }
        applyLibraryProgress(progress)
    }

    /**
     * Vuốt sang Thư viện: nền mờ đậm hiện dần, Dock và viên thuốc Tìm kiếm trượt xuống rồi ẩn,
     * để Thư viện dùng cả chiều cao màn hình (giống iOS).
     */
    private fun applyLibraryProgress(progress: Float, force: Boolean = false) {
        if (!force && progress == libraryProgress) return
        libraryProgress = progress
        val dock = binding.dockArea
        dock.translationY = progress * (dock.height + binding.homeContent.paddingBottom)
        dock.alpha = 1f - progress
        dock.visibility = if (progress >= 1f) View.INVISIBLE else View.VISIBLE
        val backdropView = binding.libraryBackdrop
        backdropView.alpha = progress
        backdropView.visibility = if (progress <= 0f) View.INVISIBLE else View.VISIBLE
    }

    private fun setupDrag() {
        dragController = DragController(binding.rootLauncher, this)
        binding.rootLauncher.touchHandler = dragController
    }

    private fun setupEditBar() {
        binding.btnUndo.setOnClickListener { viewModel.undo() }
        binding.btnRedo.setOnClickListener { viewModel.redo() }
        binding.btnDone.setOnClickListener { viewModel.exitEditMode() }
        binding.btnEdit.setOnClickListener { showEditMenu(it) }
        binding.btnAddWidget.setOnClickListener { showWidgetGallery() }
    }

    private fun setupSpotlight() {
        spotlightAdapter = AppIconAdapter(this, allowEditBadge = false)
        binding.rvSpotlight.layoutManager = GridLayoutManager(this, HomeLayout.LIST_COLUMNS)
        binding.rvSpotlight.adapter = spotlightAdapter
        binding.edtSpotlight.doAfterTextChanged { renderSpotlightResults(it?.toString().orEmpty()) }
        binding.btnCancelSpotlight.setOnClickListener { hideSpotlight() }
        binding.spotlightOverlay.setOnClickListener { hideSpotlight() }
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    readyDialog.isShowing -> readyDialog.dismiss()
                    contextMenu.isShowing -> contextMenu.dismiss()
                    wallpaperPicker.isShowing -> wallpaperPicker.dismiss()
                    optionSheet.isShowing -> optionSheet.dismiss()
                    libraryFolder.isShowing -> libraryFolder.dismiss()
                    binding.spotlightOverlay.visibility == View.VISIBLE -> hideSpotlight()
                    currentState.isEditMode -> viewModel.exitEditMode()
                    binding.vpPages.currentItem != 0 -> binding.vpPages.setCurrentItem(0, true)
                    // Launcher là màn gốc: nút Back không thoát app.
                }
            }
        })
    }

    private fun bindViewModel() {
        collectLifecycleFlow(backdrop.wallpaper) { GlassView.invalidateAll(binding.root) }
        collectLifecycleFlow(viewModel.uiState) { state ->
            if (isDragging) pendingState = state else render(state)
        }
        collectLifecycleFlow(viewModel.events) { event ->
            when (event) {
                is LauncherEvent.ShowMessage -> showToast(event.messageRes)
                LauncherEvent.WallpaperChanged -> lifecycleScope.launch {
                    backdrop.refresh(binding.rootLauncher.width, binding.rootLauncher.height)
                }
            }
        }
    }

    // endregion
    // region Render

    private fun render(state: LauncherUiState, force: Boolean = false) {
        val previous = currentState
        currentState = state

        applyTopChrome(state.isEditMode)
        binding.btnUndo.isEnabled = state.canUndo
        binding.btnUndo.alpha = if (state.canUndo) 1f else DISABLED_ALPHA
        binding.btnRedo.isEnabled = state.canRedo
        binding.btnRedo.alpha = if (state.canRedo) 1f else DISABLED_ALPHA

        val editChanged = previous.isEditMode != state.isEditMode
        val newDotsChanged = previous.newAppKeys != state.newAppKeys
        val gridChanged = previous.layout.grid != state.layout.grid
        if (gridChanged) updateIconMetrics(state.layout.grid)
        if (previous.pageTransition != state.pageTransition) {
            binding.vpPages.setPageTransformer(pageTransformer(state.pageTransition))
        }
        if (previous.sortedApps != state.sortedApps) preloadIcons(state)
        val pagesChanged = force || editChanged || newDotsChanged || gridChanged ||
            previous.layout.pages != state.layout.pages || previous.pages != state.pages ||
            previous.sortedApps != state.sortedApps || previous.libraryGroups != state.libraryGroups
        if (pagesChanged) {
            pagerAdapter.submit(state.homePages, state.layout.grid)
        } else if (previous.weather != state.weather || previous.calendar != state.calendar) {
            refreshWidgets()
        }
        if (previous.placeSearch != state.placeSearch) weatherPlaceDialog?.update(state.placeSearch)
        if (force || editChanged || previous.dock != state.dock) {
            cellBinder.bindDock(binding.dockCells, state.dock)
        }
        renderPageIndicator()
    }

    /** Tải trước icon: Dock và trang đang xem trước, rồi các trang khác, cuối cùng là app chỉ có trong Thư viện. */
    private fun preloadIcons(state: LauncherUiState) {
        preloadJob?.cancel()
        val current = binding.vpPages.currentItem
        val pages = state.pages
        val ordered = buildList {
            addAll(state.dock)
            pages.getOrNull(current)?.forEach { add(it.app) }
            pages.forEachIndexed { index, page -> if (index != current) page.forEach { add(it.app) } }
            addAll(state.sortedApps)
        }.distinctBy { it.key }
        preloadJob = lifecycleScope.launch { iconProvider.preload(ordered) }
    }

    private fun renderPageIndicator() {
        val container = binding.pageIndicator
        val total = pagerAdapter.itemCount
        val current = binding.vpPages.currentItem
        if (container.childCount != total) {
            container.removeAllViews()
            val size = resources.getDimensionPixelSize(R.dimen.launcher_page_dot_size)
            val margin = resources.getDimensionPixelSize(R.dimen.launcher_page_dot_margin)
            repeat(total) {
                val dot = View(this)
                dot.layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginStart = margin
                    marginEnd = margin
                }
                container.addView(dot)
            }
        }
        for (i in 0 until container.childCount) {
            container.getChildAt(i).setBackgroundResource(
                if (i == current) R.drawable.bg_launcher_dot_active else R.drawable.bg_launcher_dot_inactive
            )
        }
        renderSearchPill()
    }

    /**
     * Viên thuốc trên Dock: bình thường là nút "Tìm kiếm"; khi đang vuốt trang, đang sửa hoặc đang kéo icon
     * thì đổi thành chấm trang. Ở Thư viện ứng dụng thì cả vùng Dock đã ẩn (xem [applyLibraryProgress]).
     */
    private fun renderSearchPill() {
        val showDots = currentState.isEditMode || pagerScrolling || isDragging
        binding.searchPill.isClickable = !showDots
        if (binding.pageIndicator.isVisible == showDots) return
        val (shown, hidden) = if (showDots) {
            binding.pageIndicator to binding.pillSearch
        } else {
            binding.pillSearch to binding.pageIndicator
        }
        hidden.visibility = View.GONE
        shown.alpha = 0f
        shown.visibility = View.VISIBLE
        shown.animate().alpha(1f).setDuration(LauncherMotion.FADE_MS).setInterpolator(LauncherMotion.STANDARD).start()
    }

    /**
     * Cỡ icon theo lưới: không lớn hơn cỡ chuẩn, và vừa với chiều rộng, chiều cao của một ô
     * (trừ phần đệm và tên app). Trả về true nếu cỡ thay đổi.
     */
    private fun updateIconMetrics(grid: GridSize): Boolean {
        val res = resources
        val base = res.getDimensionPixelSize(R.dimen.launcher_icon_size)
        val baseLabel = res.getDimension(R.dimen.launcher_label_size)
        val width = binding.vpPages.width - 2 * res.getDimensionPixelSize(R.dimen.launcher_page_padding)
        val height = binding.vpPages.height - binding.dockArea.height
        var size = base
        if (width > 0 && height > 0) {
            val byWidth = width / grid.columns - res.getDimensionPixelSize(R.dimen.launcher_icon_cell_chrome_h)
            val byHeight = height / grid.rows - res.getDimensionPixelSize(R.dimen.launcher_icon_cell_chrome_v)
            size = minOf(base, byWidth, byHeight).coerceAtLeast(res.getDimensionPixelSize(R.dimen.launcher_icon_min_size))
        }
        val label = (baseLabel * size / base).coerceAtLeast(res.getDimension(R.dimen.launcher_label_min_size))
        if (size == pageIconSize && label == pageLabelSize) return false
        pageIconSize = size
        pageLabelSize = label
        return true
    }

    /**
     * Mỗi lần vào Launcher mà app chưa là Màn hình chính mặc định: mời đặt mặc định bằng hộp thoại
     * "Ready to try it out?". Bỏ qua lần resume ngay sau khi người dùng vừa đóng hộp thoại hệ thống.
     */
    private fun scheduleDefaultPrompt() {
        mainHandler.removeCallbacks(showDefaultPromptRunnable)
        if (skipNextDefaultPrompt) {
            skipNextDefaultPrompt = false
            return
        }
        if (DefaultLauncherHelper.isDefaultLauncher(this)) return
        binding.rootLauncher.doOnLayout { mainHandler.postDelayed(showDefaultPromptRunnable, DEFAULT_PROMPT_DELAY_MS) }
    }

    private fun maybeShowDefaultPrompt() {
        if (isFinishing || readyDialog.isShowing || isDragging || currentState.isEditMode) return
        if (contextMenu.isShowing || wallpaperPicker.isShowing || optionSheet.isShowing || libraryFolder.isShowing) return
        if (binding.spotlightOverlay.isVisible) return
        if (DefaultLauncherHelper.isDefaultLauncher(this)) return
        readyDialog.show(onSetDefault = ::requestDefaultLauncher)
    }

    // endregion

    // region LauncherHost

    override fun isNewApp(key: String): Boolean = key in currentState.newAppKeys

    override fun bindIcon(imageView: ImageView, app: LauncherApp) {
        (imageView.getTag(R.id.launcher_icon_job) as? Job)?.cancel()
        imageView.setTag(R.id.launcher_icon_key, app.key)
        val cached = iconProvider.getCached(app.key)
        if (cached != null) {
            // Gắn lại cùng một ảnh thì bỏ qua: setImageBitmap tạo drawable mới và yêu cầu layout lại.
            if ((imageView.drawable as? BitmapDrawable)?.bitmap !== cached) imageView.setImageBitmap(cached)
            return
        }
        imageView.setImageDrawable(null)
        val job = lifecycleScope.launch {
            val bitmap = iconProvider.load(app)
            if (imageView.getTag(R.id.launcher_icon_key) == app.key) imageView.setImageBitmap(bitmap)
        }
        imageView.setTag(R.id.launcher_icon_job, job)
    }

    override fun onAppClick(app: LauncherApp, anchor: View) {
        if (currentState.isEditMode) {
            showAppMenu(app, anchor)
            return
        }
        launchApp(app, anchor)
        if (binding.spotlightOverlay.visibility == View.VISIBLE) hideSpotlight()
        if (libraryFolder.isShowing) libraryFolder.dismiss(animate = false)
    }

    override fun onAppLongClick(app: LauncherApp, anchor: View) = showAppMenu(app, anchor)

    override fun onRemoveBadgeClick(app: LauncherApp) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.launcher_remove_dialog_title, app.label))
            .setMessage(R.string.launcher_remove_dialog_message)
            .setPositiveButton(R.string.launcher_remove_from_home) { _, _ -> viewModel.removeFromHome(app.key) }
            .setNeutralButton(R.string.launcher_uninstall) { _, _ -> uninstallApp(app) }
            .setNegativeButton(R.string.launcher_cancel, null)
            .show()
    }

    override fun buildLibraryItems(query: String): List<LibraryItem> {
        if (query.isNotBlank()) {
            return viewModel.searchApps(query).map { LibraryItem.App(it) }
        }
        return currentState.libraryGroups.map { group ->
            LibraryItem.Box(
                id = group.category.name,
                title = getString(libraryTitleRes(group.category)),
                apps = group.apps,
            )
        }
    }

    override fun onLibraryBoxClick(box: LibraryItem.Box, anchor: View) {
        if (contextMenu.isShowing) return
        libraryFolder.show(
            box = box,
            anchor = anchor,
            // Phía sau đã có lớp chụp màn hình làm mờ nên folder chỉ cần lớp tối;
            // không đọc được hình nền thì folder tự vẽ phần nền mờ đậm hơn.
            backdropAlpha = if (blurController.blursWallpaper) 0f else SPOTLIGHT_BACKDROP_ALPHA,
            topInset = systemBarTop,
            bottomInset = systemBarBottom,
        )
    }

    // endregion

    // region DragHost

    override fun canHandleGestureAt(rawX: Float, rawY: Float): Boolean {
        if (contextMenu.isShowing || wallpaperPicker.isShowing || optionSheet.isShowing || libraryFolder.isShowing ||
            readyDialog.isShowing
        ) {
            return false
        }
        if (binding.spotlightOverlay.visibility == View.VISIBLE) return false
        // Thanh chỉnh sửa nằm đè mép trên của trang: để các nút tự nhận chạm.
        if (binding.editBar.isVisible && binding.editBar.containsScreenPoint(rawX, rawY)) return false
        // Trang còn đang trượt: chạm lúc này để dừng trang, không tính là nhấn giữ icon hay màn hình.
        if (pagerScrollState != ViewPager2.SCROLL_STATE_IDLE) return false
        if (binding.vpPages.currentItem >= pagerAdapter.homePageCount) return false
        return binding.vpPages.containsScreenPoint(rawX, rawY) || binding.dockContainer.containsScreenPoint(rawX, rawY)
    }

    override fun hitTestIcon(rawX: Float, rawY: Float): DragSource? {
        val layouts = listOfNotNull(binding.dockCells, pagerAdapter.cellLayoutFor(binding.vpPages.currentItem))
        for (cellLayout in layouts) {
            val child = cellLayout.children.firstOrNull {
                it.visibility == View.VISIBLE && it.containsScreenPoint(rawX, rawY)
            } ?: continue
            val key = HomeCellBinder.keyOf(child) ?: continue
            HomeCellBinder.bindingOf(child)?.let { app ->
                return DragSource(key, child, app.ivIcon) { iconProvider.getCached(key) }
            }
            HomeCellBinder.widgetBindingOf(child)?.let { widget ->
                val card = widget.widgetCard
                return DragSource(key, child, card) { runCatching { card.drawToBitmap() }.getOrNull() }
            }
        }
        return null
    }

    override fun onIconLongPress(source: DragSource) {
        HomeWidget.parse(source.key)?.let { widget ->
            binding.rootLauncher.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            showWidgetMenu(widget, source.iconView)
            return
        }
        val app = currentState.apps[source.key] ?: return
        binding.rootLauncher.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        showAppMenu(app, source.iconView)
    }

    override fun onEmptyLongPress() {
        if (currentState.isEditMode) return
        binding.rootLauncher.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        viewModel.enterEditMode()
    }

    override fun onEmptyTap() = viewModel.exitEditMode()

    override fun onSwipeDown() = showSpotlight()

    override fun onDragStarted(source: DragSource) {
        contextMenu.dismiss(animate = false)
        if (!currentState.isEditMode) {
            viewModel.enterEditMode()
            render(viewModel.uiState.value)
        }
        binding.rootLauncher.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        isDragging = true
        dragKey = source.key
        hiddenKey = source.key
        lastDropTarget = null
        widgetDragOffset = null
        source.cellView.alpha = 0f
        binding.vpPages.isUserInputEnabled = false
        renderSearchPill()
        // Thêm trang trống ở cuối để có thể kéo icon sang trang mới (trừ khi trang cuối chỉ có chính icon này).
        val lastPage = currentState.layout.pages.lastOrNull().orEmpty()
        if (lastPage.any { it.key != source.key }) {
            pagerAdapter.setTrailingEmptyPage(true)
            renderPageIndicator()
        }
    }

    override fun onDragMoved(rawX: Float, rawY: Float) {
        val key = dragKey ?: return
        lastDragX = rawX
        lastDragY = rawY
        // Trang đang trượt (đổi trang ở mép): vị trí ô trên trang đang chạy hiệu ứng không đúng, chờ trang dừng.
        if (pagerScrollState != ViewPager2.SCROLL_STATE_IDLE) return
        val target = findDropTarget(key, rawX, rawY)
        if (target == lastDropTarget) return
        lastDropTarget = target
        val preview = target?.let { viewModel.previewMove(key, it) } ?: currentState.layout
        applyPreview(preview)
    }

    override fun onEdgeHover(direction: Int): Boolean {
        val next = binding.vpPages.currentItem + direction
        if (next < 0 || next >= pagerAdapter.homePageCount) return false
        lastDropTarget = null
        binding.vpPages.setCurrentItem(next, true)
        return true
    }

    override fun onDrop(rawX: Float, rawY: Float) {
        val key = dragKey ?: return
        val target = if (rawX.isNaN() || rawY.isNaN()) null else findDropTarget(key, rawX, rawY)
        target?.let { viewModel.moveItem(key, it) }

        isDragging = false
        pendingState = null
        lastDropTarget = null
        lastDragX = Float.NaN
        lastDragY = Float.NaN
        binding.vpPages.isUserInputEnabled = true
        val state = viewModel.uiState.value
        render(state, force = true)
        renderSearchPill()
        val page = state.layout.pageIndexOf(key)
        if (page >= 0 && page != binding.vpPages.currentItem) binding.vpPages.setCurrentItem(page, false)
    }

    override fun findIconRectOnScreen(key: String): Rect? {
        val view = findCellView(key) ?: return null
        val icon = HomeCellBinder.bindingOf(view)?.ivIcon
            ?: HomeCellBinder.widgetBindingOf(view)?.widgetCard
            ?: return null
        if (!icon.isShown) return null
        val location = IntArray(2).also { icon.getLocationOnScreen(it) }
        return Rect(location[0], location[1], location[0] + icon.width, location[1] + icon.height)
    }

    override fun onDragFinished(key: String) {
        hiddenKey = null
        dragKey = null
        widgetDragOffset = null
        findCellView(key)?.alpha = 1f
    }

    /** Ô thả dưới ngón tay: Dock nếu đang ở trên Dock, ngược lại là ô trên trang hiện tại. */
    private fun findDropTarget(key: String, rawX: Float, rawY: Float): DropTarget? {
        val isWidget = HomeWidget.isWidgetKey(key)
        if (binding.dockContainer.containsScreenPoint(rawX, rawY)) {
            // Widget không vào được Dock: thả ở đây thì widget về chỗ cũ.
            if (isWidget) return null
            val others = currentState.layout.dock.count { it != key }
            val count = (others + 1).coerceAtMost(HomeLayout.DOCK_SIZE)
            val location = IntArray(2).also { binding.dockCells.getLocationOnScreen(it) }
            return DropTarget.Dock(binding.dockCells.slotAt(rawX - location[0], count))
        }
        if (!binding.vpPages.containsScreenPoint(rawX, rawY)) return null
        val page = binding.vpPages.currentItem
        if (page >= pagerAdapter.homePageCount) return null
        val cellLayout = pagerAdapter.cellLayoutFor(page) ?: return null
        // Trang phủ kín ViewPager2 nên lấy gốc toạ độ của ViewPager2: vẫn đúng khi trang còn đang trượt/xoay.
        val location = IntArray(2).also { binding.vpPages.getLocationOnScreen(it) }
        val (x, y) = cellLayout.cellAt(rawX - location[0], rawY - location[1])
        if (!isWidget) return DropTarget.Page(page, x, y)
        // Widget: giữ đúng ô ngón tay đang chạm trên widget, toạ độ đích là góc trên trái.
        val offset = widgetDragOffset ?: run {
            val item = currentState.layout.findItem(key)
            val onThisPage = currentState.layout.pageIndexOf(key) == page
            val computed = if (item != null && onThisPage) {
                (x - item.x).coerceIn(0, item.spanX - 1) to (y - item.y).coerceIn(0, item.spanY - 1)
            } else {
                0 to 0
            }
            computed.also { widgetDragOffset = it }
        }
        return DropTarget.Page(page, (x - offset.first).coerceAtLeast(0), (y - offset.second).coerceAtLeast(0))
    }

    /** Cho các icon trượt tới vị trí xem trước; icon bị đẩy khỏi trang hiện tại thì tạm ẩn. */
    private fun applyPreview(layout: HomeLayout) {
        pagerAdapter.forEachAttachedPage { index, cellLayout ->
            val items = layout.pages.getOrNull(index).orEmpty().associateBy { it.key }
            cellLayout.updatePositions(animate = true) {
                cellLayout.children.forEach { child ->
                    val item = HomeCellBinder.keyOf(child)?.let { items[it] }
                    if (item == null) {
                        child.visibility = View.INVISIBLE
                    } else {
                        val params = child.layoutParams as CellLayout.LayoutParams
                        params.cellX = item.x
                        params.cellY = item.y
                        child.visibility = View.VISIBLE
                    }
                }
            }
        }
        binding.dockCells.updatePositions(animate = true) {
            binding.dockCells.centerCount = layout.dock.size
            binding.dockCells.children.forEach { child ->
                val index = HomeCellBinder.keyOf(child)?.let { layout.dock.indexOf(it) } ?: -1
                if (index < 0) {
                    child.visibility = View.INVISIBLE
                } else {
                    (child.layoutParams as CellLayout.LayoutParams).cellX = index
                    child.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun findCellView(key: String): View? {
        binding.dockCells.children.firstOrNull { HomeCellBinder.keyOf(it) == key }?.let { return it }
        var found: View? = null
        pagerAdapter.forEachAttachedPage { _, cellLayout ->
            if (found == null) found = cellLayout.children.firstOrNull { HomeCellBinder.keyOf(it) == key }
        }
        return found
    }

    private fun View.containsScreenPoint(rawX: Float, rawY: Float): Boolean {
        val location = IntArray(2).also { getLocationOnScreen(it) }
        return rawX >= location[0] && rawX < location[0] + width && rawY >= location[1] && rawY < location[1] + height
    }

    // endregion

    // region Actions

    private fun showEditMenu(anchor: View) {
        val items = listOf(
            GlassContextMenu.Item(MENU_WALLPAPER, R.string.launcher_wallpaper, R.drawable.ic_launcher_menu_wallpaper),
            GlassContextMenu.Item(MENU_GRID, R.string.launcher_grid, R.drawable.ic_launcher_menu_grid),
            GlassContextMenu.Item(MENU_TRANSITION, R.string.launcher_transition, R.drawable.ic_launcher_menu_transition),
            GlassContextMenu.Item(MENU_ADD_WIDGET, R.string.launcher_widget_add, R.drawable.ic_launcher_menu_widget),
        )
        contextMenu.show(anchor, items, lifted = null, onSelect = { item ->
            when (item.id) {
                MENU_WALLPAPER -> showWallpaperPicker()
                MENU_GRID -> showGridPicker()
                MENU_TRANSITION -> showTransitionPicker()
                MENU_ADD_WIDGET -> showWidgetGallery()
            }
        })
    }

    /** Bảng chọn lưới: mỗi lựa chọn là hình thu nhỏ màn Home với số cột, số hàng tương ứng. */
    private fun showGridPicker() {
        val current = currentState.layout.grid
        val width = resources.getDimensionPixelSize(R.dimen.launcher_option_preview_width)
        val height = resources.getDimensionPixelSize(R.dimen.launcher_option_preview_height)
        val options = GridSize.OPTIONS.map { grid ->
            GlassOptionSheet.Option(
                id = grid.id,
                label = getString(R.string.launcher_grid_option, grid.columns, grid.rows),
                previewWidth = width,
                previewHeight = height,
                selected = grid == current,
                createPreview = { context -> GridPreviewView(context, grid) },
            )
        }
        optionSheet.show(
            title = getString(R.string.launcher_grid),
            hint = getString(R.string.launcher_grid_hint),
            bottomInset = binding.homeContent.paddingBottom,
            options = options,
            onSelect = { option -> viewModel.changeGrid(GridSize.fromId(option.id)) },
        )
    }

    /** Bảng chọn hiệu ứng: mỗi ô tự chạy thử hiệu ứng; chọn xong thì chạy thử thêm một lần trên màn Home thật. */
    private fun showTransitionPicker() {
        val current = currentState.pageTransition
        val width = resources.getDimensionPixelSize(R.dimen.launcher_option_preview_width)
        val height = resources.getDimensionPixelSize(R.dimen.launcher_option_preview_height)
        val options = PageTransition.entries.map { transition ->
            GlassOptionSheet.Option(
                id = transition.name,
                label = getString(transitionNameRes(transition)),
                previewWidth = width,
                previewHeight = height,
                selected = transition == current,
                createPreview = { context -> TransitionPreviewView(context, transition) },
            )
        }
        optionSheet.show(
            title = getString(R.string.launcher_transition),
            hint = getString(R.string.launcher_transition_hint),
            bottomInset = binding.homeContent.paddingBottom,
            options = options,
            onSelect = { option ->
                viewModel.setPageTransition(PageTransition.fromId(option.id))
                previewPageTransition()
            },
        )
    }

    // region Widget

    override fun onWidgetClick(widget: HomeWidget, anchor: View) {
        if (currentState.isEditMode) {
            showWidgetMenu(widget, anchor)
            return
        }
        when (widget.kind) {
            WidgetKind.CLOCK, WidgetKind.ANALOG_CLOCK ->
                safeStartActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS), R.string.launcher_open_failed)

            WidgetKind.WEATHER -> showWeatherPlaceChooser()

            WidgetKind.CALENDAR -> if (currentState.calendar.hasPermission) {
                val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").also {
                    ContentUris.appendId(it, System.currentTimeMillis())
                }.build()
                safeStartActivity(Intent(Intent.ACTION_VIEW, uri), R.string.launcher_open_failed)
            } else {
                calendarPermission.launch(Manifest.permission.READ_CALENDAR)
            }

            WidgetKind.BATTERY ->
                safeStartActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), R.string.launcher_settings_failed)
        }
    }

    override fun onWidgetRemoveClick(widget: HomeWidget) = viewModel.removeWidget(widget.key)

    /** Menu kính khi nhấn giữ widget: Sửa màn hình chính, Đổi vị trí (Thời tiết), Xoá widget. */
    private fun showWidgetMenu(widget: HomeWidget, anchor: View) {
        val items = buildList {
            if (!currentState.isEditMode) {
                add(GlassContextMenu.Item(MENU_EDIT, R.string.launcher_edit_home, R.drawable.ic_launcher_menu_edit))
            }
            if (widget.kind == WidgetKind.WEATHER) {
                add(GlassContextMenu.Item(MENU_WEATHER_PLACE, R.string.launcher_weather_choose_place, R.drawable.ic_launcher_menu_location))
            }
            add(
                GlassContextMenu.Item(
                    MENU_REMOVE_WIDGET,
                    R.string.launcher_widget_remove,
                    R.drawable.ic_launcher_menu_remove,
                    destructive = true,
                )
            )
        }
        val lifted = runCatching { BitmapDrawable(resources, anchor.drawToBitmap()) }.getOrNull()
        contextMenu.show(anchor, items, lifted, onSelect = { item ->
            when (item.id) {
                MENU_EDIT -> viewModel.enterEditMode()
                MENU_WEATHER_PLACE -> showWeatherPlaceChooser()
                MENU_REMOVE_WIDGET -> viewModel.removeWidget(widget.key)
            }
        })
    }

    /** Bảng Thêm widget: chọn cỡ Nhỏ / Vừa, mỗi loại có bản xem trước với dữ liệu thật. */
    private fun showWidgetGallery() {
        val res = resources
        val small = res.getDimensionPixelSize(R.dimen.launcher_widget_preview_small)
        val mediumWidth = res.getDimensionPixelSize(R.dimen.launcher_widget_preview_medium_width)
        val sizes = listOf(WidgetSize.SMALL, WidgetSize.MEDIUM)
        val snapshot = widgetSnapshot
        val segments = GlassOptionSheet.Segments(
            labels = listOf(getString(R.string.launcher_widget_size_small), getString(R.string.launcher_widget_size_medium)),
            selected = 0,
            optionsFor = { index ->
                val size = sizes[index]
                val width = if (size == WidgetSize.SMALL) small else mediumWidth
                val height = (width * HomeWidgetViews.aspectOf(size)).toInt()
                WidgetKind.entries.map { kind ->
                    GlassOptionSheet.Option(
                        id = "${kind.id}$WIDGET_OPTION_SEPARATOR${size.name}",
                        label = getString(HomeWidgetViews.nameRes(kind)),
                        previewWidth = width,
                        previewHeight = height,
                        createPreview = { context -> HomeWidgetViews.createPreviewCard(context, kind, size, snapshot) },
                    )
                }
            },
        )
        optionSheet.show(
            title = getString(R.string.launcher_widget_add),
            hint = getString(R.string.launcher_widget_add_hint),
            bottomInset = binding.homeContent.paddingBottom,
            options = emptyList(),
            onSelect = { option -> addWidgetFromOption(option.id) },
            segments = segments,
        )
    }

    private fun addWidgetFromOption(optionId: String) {
        val kind = WidgetKind.fromId(optionId.substringBefore(WIDGET_OPTION_SEPARATOR)) ?: return
        val size = WidgetSize.entries.firstOrNull { it.name == optionId.substringAfter(WIDGET_OPTION_SEPARATOR) }
            ?: WidgetSize.SMALL
        val page = binding.vpPages.currentItem.coerceIn(0, (currentState.layout.pages.size - 1).coerceAtLeast(0))
        if (page != binding.vpPages.currentItem) binding.vpPages.setCurrentItem(page, true)
        viewModel.addWidget(kind, size, page)
        // Thời tiết chưa có thành phố và chưa có quyền vị trí: hỏi luôn để widget có dữ liệu.
        val weather = currentState.weather
        if (kind == WidgetKind.WEATHER && weather.manualPlace == null && !hasLocationPermission()) {
            showWeatherPlaceChooser()
        } else if (kind == WidgetKind.CALENDAR && !currentState.calendar.hasPermission) {
            calendarPermission.launch(Manifest.permission.READ_CALENDAR)
        }
    }

    private fun showWeatherPlaceChooser() {
        if (weatherPlaceDialog?.isShowing == true) return
        val dialog = WeatherPlaceDialog(
            context = this,
            onSearch = viewModel::searchWeatherPlaces,
            onPick = viewModel::setWeatherPlace,
            onUseDeviceLocation = ::useDeviceLocationForWeather,
            onClosed = {
                weatherPlaceDialog = null
                viewModel.clearPlaceSearch()
            },
        )
        weatherPlaceDialog = dialog
        dialog.show()
        dialog.update(currentState.placeSearch)
    }

    private fun useDeviceLocationForWeather() {
        if (hasLocationPermission()) {
            viewModel.setWeatherPlace(null)
        } else {
            locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun onBatteryChanged(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val percent = if (level >= 0 && scale > 0) level * PERCENT / scale else -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val updated = BatteryInfo(percent, charging)
        if (updated == battery) return
        battery = updated
        refreshWidgets()
    }

    /** Vẽ lại nội dung widget trên các trang đang hiển thị (trang khác sẽ được vẽ khi gắn lại). */
    private fun refreshWidgets() {
        if (!::pagerAdapter.isInitialized) return
        val snapshot = widgetSnapshot
        pagerAdapter.forEachAttachedPage { _, cellLayout -> cellBinder.refreshWidgets(cellLayout, snapshot) }
    }

    // endregion

    private fun previewPageTransition() {
        val pager = binding.vpPages
        val from = pager.currentItem
        val target = if (from + 1 < pagerAdapter.itemCount) from + 1 else from - 1
        if (target < 0) return
        transitionPreviewFrom = from
        mainHandler.removeCallbacks(transitionPreviewBack)
        mainHandler.postDelayed({
            if (isDragging) return@postDelayed
            pager.setCurrentItem(target, true)
            mainHandler.postDelayed(transitionPreviewBack, TRANSITION_PREVIEW_HOLD_MS)
        }, TRANSITION_PREVIEW_DELAY_MS)
    }

    @StringRes
    private fun transitionNameRes(transition: PageTransition): Int = when (transition) {
        PageTransition.SLIDE -> R.string.launcher_transition_slide
        PageTransition.CUBE -> R.string.launcher_transition_cube
        PageTransition.DEPTH -> R.string.launcher_transition_depth
        PageTransition.ZOOM -> R.string.launcher_transition_zoom
        PageTransition.STACK -> R.string.launcher_transition_stack
    }

    /** Launcher tự quản lý hình nền: chọn hình có sẵn hoặc ảnh trong máy, đặt luôn làm hình nền hệ thống. */
    private fun showWallpaperPicker() {
        wallpaperPicker.show(
            bottomInset = binding.homeContent.paddingBottom,
            onPreset = { preset ->
                viewModel.applyWallpaperPreset(preset, binding.rootLauncher.width, binding.rootLauncher.height)
            },
            onPickPhoto = {
                runCatching {
                    pickWallpaperPhoto.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }.onFailure { showToast(R.string.launcher_settings_failed) }
            },
        )
    }

    /** Menu kính khi nhấn giữ icon: icon được nhấc lên trên nền mờ, mục Xoá ứng dụng màu đỏ. */
    private fun showAppMenu(app: LauncherApp, anchor: View) {
        val layout = currentState.layout
        val pageIndex = layout.pageIndexOf(app.key)
        val inDock = layout.isInDock(app.key)
        val onHome = pageIndex >= 0 || inDock

        val items = buildList {
            add(GlassContextMenu.Item(MENU_UNINSTALL, R.string.launcher_uninstall, R.drawable.ic_launcher_menu_delete, destructive = true))
            if (!currentState.isEditMode && onHome) {
                add(GlassContextMenu.Item(MENU_EDIT, R.string.launcher_edit_home, R.drawable.ic_launcher_menu_edit))
            }
            if (onHome) {
                add(
                    GlassContextMenu.Item(
                        MENU_TOGGLE_DOCK,
                        if (inDock) R.string.launcher_remove_from_dock else R.string.launcher_add_to_dock,
                        R.drawable.ic_launcher_menu_dock,
                    )
                )
            }
            if (pageIndex > 0) {
                add(GlassContextMenu.Item(MENU_PREV_PAGE, R.string.launcher_move_prev_page, R.drawable.ic_launcher_menu_prev))
            }
            if (pageIndex >= 0) {
                add(GlassContextMenu.Item(MENU_NEXT_PAGE, R.string.launcher_move_next_page, R.drawable.ic_launcher_menu_next))
            }
            if (onHome) {
                add(GlassContextMenu.Item(MENU_REMOVE_HOME, R.string.launcher_remove_from_home, R.drawable.ic_launcher_menu_remove))
            } else {
                add(GlassContextMenu.Item(MENU_ADD_HOME, R.string.launcher_add_to_home, R.drawable.ic_launcher_menu_add))
            }
            add(GlassContextMenu.Item(MENU_APP_INFO, R.string.launcher_app_info, R.drawable.ic_launcher_menu_info))
        }

        val lifted = iconProvider.getCached(app.key)?.let { BitmapDrawable(resources, it) }
            ?: (anchor as? ImageView)?.drawable?.constantState?.newDrawable(resources)
        contextMenu.show(anchor, items, lifted, onSelect = { item ->
            when (item.id) {
                MENU_EDIT -> viewModel.enterEditMode()
                MENU_TOGGLE_DOCK -> viewModel.toggleDock(app.key)
                MENU_PREV_PAGE -> viewModel.moveToPage(app.key, pageIndex - 1)
                MENU_NEXT_PAGE -> viewModel.moveToPage(app.key, pageIndex + 1)
                MENU_REMOVE_HOME -> viewModel.removeFromHome(app.key)
                MENU_ADD_HOME -> viewModel.addToHome(app.key)
                MENU_APP_INFO -> openAppInfo(app)
                MENU_UNINSTALL -> uninstallApp(app)
            }
        })
    }

    private fun launchApp(app: LauncherApp, anchor: View) {
        val launcherApps = getSystemService(LauncherApps::class.java)
        val bounds = Rect().also { anchor.getGlobalVisibleRect(it) }
        val options = ActivityOptions.makeScaleUpAnimation(anchor, 0, 0, anchor.width, anchor.height).toBundle()
        runCatching {
            launcherApps?.startMainActivity(ComponentName(app.packageName, app.activityName), app.user, bounds, options)
                ?: error("LauncherApps unavailable")
        }.onSuccess {
            viewModel.onAppLaunched(app.key)
        }.onFailure { showToast(R.string.launcher_open_failed) }
    }

    private fun openAppInfo(app: LauncherApp) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null))
        safeStartActivity(intent, R.string.launcher_settings_failed)
    }

    private fun uninstallApp(app: LauncherApp) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null))
        safeStartActivity(intent, R.string.launcher_settings_failed)
    }

    private fun requestDefaultLauncher() {
        try {
            roleRequestLauncher.launch(DefaultLauncherHelper.createRequestIntent(this))
        } catch (e: ActivityNotFoundException) {
            safeStartActivity(DefaultLauncherHelper.fallbackIntent(), R.string.launcher_settings_failed)
        }
    }

    private fun showSpotlight() {
        if (binding.spotlightOverlay.isVisible) return
        binding.edtSpotlight.setText("")
        renderSpotlightResults("")
        // Phía sau đã có lớp chụp màn hình làm mờ; không đọc được hình nền thì lớp phủ tự vẽ ảnh nền mờ.
        binding.spotlightOverlay.backdropAlpha = if (blurController.blursWallpaper) 0f else SPOTLIGHT_BACKDROP_ALPHA
        binding.spotlightOverlay.alpha = 0f
        binding.spotlightOverlay.visibility = View.VISIBLE
        binding.spotlightOverlay.animate().alpha(1f).setDuration(LauncherMotion.OVERLAY_IN_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED).start()
        // Nội dung trượt nhẹ xuống khi hiện, giống iOS.
        binding.spotlightOverlay.getChildAt(0)?.let { content ->
            content.translationY = -resources.getDimension(R.dimen.launcher_spotlight_slide)
            content.animate().translationY(0f).setDuration(LauncherMotion.OVERLAY_IN_MS)
                .setInterpolator(LauncherMotion.EMPHASIZED).start()
        }
        blurController.setBlurred(binding.spotlightOverlay, true)
        binding.edtSpotlight.requestFocus()
        getSystemService(InputMethodManager::class.java)?.showSoftInput(binding.edtSpotlight, 0)
    }

    private fun hideSpotlight() {
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(binding.edtSpotlight.windowToken, 0)
        binding.spotlightOverlay.animate().alpha(0f).setDuration(LauncherMotion.OVERLAY_OUT_MS)
            .setInterpolator(LauncherMotion.EXIT).withEndAction {
            binding.spotlightOverlay.visibility = View.GONE
        }.start()
        blurController.setBlurred(binding.spotlightOverlay, false)
    }

    private fun renderSpotlightResults(query: String) {
        val results = if (query.isBlank()) viewModel.suggestedApps() else viewModel.searchApps(query)
        binding.tvSpotlightTitle.setText(
            when {
                query.isBlank() -> R.string.launcher_suggestions
                results.isEmpty() -> R.string.launcher_no_results
                else -> R.string.launcher_search_apps
            }
        )
        spotlightAdapter.submit(results)
    }

    private fun refreshDynamicIcons() {
        if (iconProvider.refreshDynamicIcons() && !isDragging) render(currentState, force = true)
    }

    private fun safeStartActivity(intent: Intent, @StringRes errorRes: Int) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            showToast(errorRes)
        } catch (e: SecurityException) {
            showToast(errorRes)
        }
    }

    private fun showToast(@StringRes messageRes: Int) =
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show()

    // endregion

    @StringRes
    private fun libraryTitleRes(category: LibraryCategory): Int = when (category) {
        LibraryCategory.SUGGESTIONS -> R.string.launcher_suggestions
        LibraryCategory.RECENT -> R.string.launcher_library_recent
        LibraryCategory.SOCIAL -> R.string.launcher_category_social
        LibraryCategory.PRODUCTIVITY -> R.string.launcher_category_productivity
        LibraryCategory.IMAGE -> R.string.launcher_category_image
        LibraryCategory.VIDEO -> R.string.launcher_category_video
        LibraryCategory.AUDIO -> R.string.launcher_category_audio
        LibraryCategory.GAMES -> R.string.launcher_category_games
        LibraryCategory.NEWS -> R.string.launcher_category_news
        LibraryCategory.MAPS -> R.string.launcher_category_maps
        LibraryCategory.ACCESSIBILITY -> R.string.launcher_category_accessibility
        LibraryCategory.OTHER -> R.string.launcher_category_other
    }

    private companion object {
        /** Chờ Home vẽ xong rồi mới hiện hộp thoại mời đặt mặc định. */
        const val DEFAULT_PROMPT_DELAY_MS = 450L
        const val MENU_EDIT = 1
        const val MENU_TOGGLE_DOCK = 2
        const val MENU_PREV_PAGE = 3
        const val MENU_NEXT_PAGE = 4
        const val MENU_REMOVE_HOME = 5
        const val MENU_ADD_HOME = 6
        const val MENU_APP_INFO = 7
        const val MENU_UNINSTALL = 8
        const val MENU_WALLPAPER = 9
        const val MENU_GRID = 10
        const val MENU_TRANSITION = 11
        const val MENU_ADD_WIDGET = 12
        const val MENU_REMOVE_WIDGET = 13
        const val MENU_WEATHER_PLACE = 14

        /** Tải lại lịch (và thời tiết nếu đã cũ) mỗi 15 phút khi đang ở màn Home. */
        const val WIDGET_DATA_REFRESH_MINUTES = 15
        const val WIDGET_OPTION_SEPARATOR = ':'
        const val PERCENT = 100

        const val DISABLED_ALPHA = 0.4f
        const val SPOTLIGHT_BACKDROP_ALPHA = 0.9f

        /** Giữ chấm trang thêm một lúc sau khi vuốt xong rồi mới hiện lại chữ Tìm kiếm. */
        const val PILL_DOTS_HOLD_MS = 1200L

        /** Chạy thử hiệu ứng: chờ bảng chọn đóng, giữ ở trang sau một lúc rồi quay lại. */
        const val TRANSITION_PREVIEW_DELAY_MS = 250L
        const val TRANSITION_PREVIEW_HOLD_MS = 700L
    }
}
