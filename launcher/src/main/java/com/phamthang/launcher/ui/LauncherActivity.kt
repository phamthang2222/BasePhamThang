package com.phamthang.launcher.ui

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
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
import androidx.core.view.children
import androidx.core.view.doOnLayout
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
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.model.LibraryCategory
import com.phamthang.launcher.model.PageTransition
import com.phamthang.launcher.ui.adapter.AppIconAdapter
import com.phamthang.launcher.ui.adapter.HomeCellBinder
import com.phamthang.launcher.ui.adapter.HomePagerAdapter
import com.phamthang.launcher.ui.drag.DragController
import com.phamthang.launcher.ui.drag.DragHost
import com.phamthang.launcher.ui.drag.DragSource
import com.phamthang.launcher.ui.library.LibraryFolderOverlay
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
    private lateinit var libraryFolder: LibraryFolderOverlay
    private lateinit var optionSheet: GlassOptionSheet
    private var currentState = LauncherUiState()
    private var pendingState: LauncherUiState? = null
    private var preloadJob: Job? = null

    /** 0 = đang ở trang Home, 1 = đang ở Thư viện; ở giữa khi đang vuốt. */
    private var libraryProgress = -1f
    private var systemBarTop = 0
    private var systemBarBottom = 0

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

    private val roleRequestLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { updateDefaultBanner() }

    /** Photo Picker hệ thống: không cần quyền đọc ảnh. */
    private val pickWallpaperPhoto =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                viewModel.applyWallpaperImage(uri, binding.rootLauncher.width, binding.rootLauncher.height)
            }
        }

    override val isEditMode: Boolean get() = currentState.isEditMode

    override val glassBackdrop: BlurredWallpaper? get() = backdrop.wallpaper.value

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityLauncherBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets()
        blurController = HomeBlurController(this, binding.homeContent)
        contextMenu = GlassContextMenu(binding.rootLauncher, blurController)
        wallpaperPicker = WallpaperPickerPanel(binding.rootLauncher, blurController)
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
    }

    override fun onResume() {
        super.onResume()
        updateDefaultBanner()
        refreshDynamicIcons()
        // Hình nền có thể vừa đổi trong lúc rời launcher: làm lại ảnh nền mờ nếu cần.
        binding.rootLauncher.doOnLayout { root ->
            lifecycleScope.launch { backdrop.refresh(root.width, root.height) }
        }
    }

    override fun onStop() {
        super.onStop()
        runCatching { unregisterReceiver(dateReceiver) }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(showSearchPillRunnable)
        mainHandler.removeCallbacks(transitionPreviewBack)
        super.onDestroy()
    }

    /** Bấm nút Home khi đang ở launcher: đóng tìm kiếm, thoát chế độ sửa hoặc về trang đầu (giống iOS). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        when {
            contextMenu.isShowing -> contextMenu.dismiss()
            wallpaperPicker.isShowing -> wallpaperPicker.dismiss()
            optionSheet.isShowing -> optionSheet.dismiss()
            libraryFolder.isShowing -> libraryFolder.dismiss()
            binding.spotlightOverlay.visibility == View.VISIBLE -> hideSpotlight()
            currentState.isEditMode -> viewModel.exitEditMode()
            else -> binding.vpPages.setCurrentItem(0, true)
        }
    }

    // region Setup

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLauncher) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            systemBarTop = bars.top
            systemBarBottom = bars.bottom
            binding.homeContent.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            binding.spotlightOverlay.setPadding(
                binding.spotlightOverlay.paddingLeft,
                bars.top,
                binding.spotlightOverlay.paddingRight,
                bars.bottom,
            )
            insets
        }
    }

    private fun setupPager() {
        pagerAdapter = HomePagerAdapter(this, cellBinder)
        binding.vpPages.adapter = pagerAdapter
        binding.vpPages.offscreenPageLimit = 1
        // Gắn lại trang ngay trên view cũ, không có hiệu ứng thay thế.
        (binding.vpPages.getChildAt(0) as? RecyclerView)?.itemAnimator = null
        binding.vpPages.setPageTransformer(PageTransitions.transformer(PageTransition.DEFAULT))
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

    /** Android 12+: làm mờ thêm ảnh nền đã mờ sẵn để nền Thư viện mờ đậm như iOS. */
    private fun setupLibraryBackdrop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val radius = resources.getDimension(R.dimen.launcher_library_extra_blur_radius)
            binding.libraryBackdrop.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
        }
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
        binding.btnSetDefault.setOnClickListener { requestDefaultLauncher() }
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

        binding.editBar.visibility = if (state.isEditMode) View.VISIBLE else View.GONE
        binding.btnUndo.isEnabled = state.canUndo
        binding.btnUndo.alpha = if (state.canUndo) 1f else DISABLED_ALPHA
        binding.btnRedo.isEnabled = state.canRedo
        binding.btnRedo.alpha = if (state.canRedo) 1f else DISABLED_ALPHA
        if (state.isEditMode) binding.bannerDefault.visibility = View.GONE else updateDefaultBanner()

        val editChanged = previous.isEditMode != state.isEditMode
        val newDotsChanged = previous.newAppKeys != state.newAppKeys
        val gridChanged = previous.layout.grid != state.layout.grid
        if (gridChanged) updateIconMetrics(state.layout.grid)
        if (previous.pageTransition != state.pageTransition) {
            binding.vpPages.setPageTransformer(PageTransitions.transformer(state.pageTransition))
        }
        if (previous.sortedApps != state.sortedApps) preloadIcons(state)
        if (force || editChanged || newDotsChanged || gridChanged || previous.pages != state.pages ||
            previous.sortedApps != state.sortedApps || previous.libraryGroups != state.libraryGroups
        ) {
            pagerAdapter.submit(state.pages, state.layout.grid)
        }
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

    private fun updateDefaultBanner() {
        val show = !currentState.isEditMode && !DefaultLauncherHelper.isDefaultLauncher(this)
        binding.bannerDefault.visibility = if (show) View.VISIBLE else View.GONE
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
            // Android 12+: Thư viện phía sau được làm mờ thêm bằng RenderEffect, nền Thư viện vốn đã mờ,
            // nên folder chỉ cần lớp tối. Máy cũ không có RenderEffect: folder tự vẽ ảnh nền mờ.
            backdropAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0f else SPOTLIGHT_BACKDROP_ALPHA,
            topInset = systemBarTop,
            bottomInset = systemBarBottom,
        )
    }

    // endregion

    // region DragHost

    override fun canHandleGestureAt(rawX: Float, rawY: Float): Boolean {
        if (contextMenu.isShowing || wallpaperPicker.isShowing || optionSheet.isShowing || libraryFolder.isShowing) {
            return false
        }
        if (binding.spotlightOverlay.visibility == View.VISIBLE) return false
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
            val iconView = HomeCellBinder.bindingOf(child)?.ivIcon ?: continue
            return DragSource(key, child, iconView, iconProvider.getCached(key))
        }
        return null
    }

    override fun onIconLongPress(source: DragSource) {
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
        binding.vpPages.isUserInputEnabled = true
        val state = viewModel.uiState.value
        render(state, force = true)
        renderSearchPill()
        val page = state.layout.pageIndexOf(key)
        if (page >= 0 && page != binding.vpPages.currentItem) binding.vpPages.setCurrentItem(page, false)
    }

    override fun findIconRectOnScreen(key: String): Rect? {
        val view = findCellView(key) ?: return null
        val icon = HomeCellBinder.bindingOf(view)?.ivIcon ?: return null
        if (!icon.isShown) return null
        val location = IntArray(2).also { icon.getLocationOnScreen(it) }
        return Rect(location[0], location[1], location[0] + icon.width, location[1] + icon.height)
    }

    override fun onDragFinished(key: String) {
        hiddenKey = null
        dragKey = null
        findCellView(key)?.alpha = 1f
    }

    /** Ô thả dưới ngón tay: Dock nếu đang ở trên Dock, ngược lại là ô trên trang hiện tại. */
    private fun findDropTarget(key: String, rawX: Float, rawY: Float): DropTarget? {
        if (binding.dockContainer.containsScreenPoint(rawX, rawY)) {
            val others = currentState.layout.dock.count { it != key }
            val count = (others + 1).coerceAtMost(HomeLayout.DOCK_SIZE)
            val location = IntArray(2).also { binding.dockCells.getLocationOnScreen(it) }
            return DropTarget.Dock(binding.dockCells.slotAt(rawX - location[0], count))
        }
        if (!binding.vpPages.containsScreenPoint(rawX, rawY)) return null
        val page = binding.vpPages.currentItem
        if (page >= pagerAdapter.homePageCount) return null
        val cellLayout = pagerAdapter.cellLayoutFor(page) ?: return null
        val location = IntArray(2).also { cellLayout.getLocationOnScreen(it) }
        val (x, y) = cellLayout.cellAt(rawX - location[0], rawY - location[1])
        return DropTarget.Page(page, x, y)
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
        )
        contextMenu.show(anchor, items, lifted = null, onSelect = { item ->
            when (item.id) {
                MENU_WALLPAPER -> showWallpaperPicker()
                MENU_GRID -> showGridPicker()
                MENU_TRANSITION -> showTransitionPicker()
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
        if (binding.spotlightOverlay.visibility == View.VISIBLE) return
        binding.edtSpotlight.setText("")
        renderSpotlightResults("")
        // Android 12+ đã làm mờ hình nền bằng hệ thống; máy cũ thì lớp phủ tự vẽ ảnh nền mờ.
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

        const val DISABLED_ALPHA = 0.4f
        const val SPOTLIGHT_BACKDROP_ALPHA = 0.9f

        /** Giữ chấm trang thêm một lúc sau khi vuốt xong rồi mới hiện lại chữ Tìm kiếm. */
        const val PILL_DOTS_HOLD_MS = 1200L

        /** Chạy thử hiệu ứng: chờ bảng chọn đóng, giữ ở trang sau một lúc rồi quay lại. */
        const val TRANSITION_PREVIEW_DELAY_MS = 250L
        const val TRANSITION_PREVIEW_HOLD_MS = 700L
    }
}
