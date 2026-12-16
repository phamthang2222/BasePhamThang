package com.phamthang.base.ui.feature.launcher

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Menu
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.phamthang.base.R
import com.phamthang.base.databinding.ActivityLauncherBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.model.HomeLayout
import com.phamthang.base.model.LauncherApp
import com.phamthang.base.ui.feature.launcher.adapter.AppIconAdapter
import com.phamthang.base.ui.feature.launcher.adapter.HomePagerAdapter
import com.phamthang.base.utils.DefaultLauncherHelper
import com.phamthang.base.utils.IconProvider
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Màn hình chính (HOME) kiểu iOS.
 *
 * Không kế thừa BaseActivity vì launcher không được hiện quảng cáo khi mở lại,
 * không được chuyển sang màn "mất mạng" và phải luôn hiện hình nền hệ thống.
 */
@AndroidEntryPoint
class LauncherActivity : AppCompatActivity(), LauncherHost {

    @Inject
    lateinit var iconProvider: IconProvider

    private lateinit var binding: ActivityLauncherBinding
    private val viewModel: LauncherViewModel by viewModels()

    private lateinit var pagerAdapter: HomePagerAdapter
    private lateinit var dockAdapter: AppIconAdapter
    private lateinit var spotlightAdapter: AppIconAdapter
    private var currentState = LauncherUiState()
    private var isDragging = false
    private var pendingState: LauncherUiState? = null

    private val roleRequestLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { updateDefaultBanner() }

    override val isEditMode: Boolean get() = currentState.isEditMode

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityLauncherBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets()
        setupPager()
        setupDock()
        setupEditBar()
        setupSpotlight()
        setupBackHandling()
        bindViewModel()
    }

    override fun onResume() {
        super.onResume()
        AppOpenManager.getInstance().disableAppResumeWithActivity(LauncherActivity::class.java)
        updateDefaultBanner()
    }

    /** Bấm nút Home khi đang ở launcher: đóng tìm kiếm, thoát chế độ sửa hoặc về trang đầu (giống iOS). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        when {
            binding.spotlightOverlay.visibility == View.VISIBLE -> hideSpotlight()
            currentState.isEditMode -> viewModel.exitEditMode()
            else -> binding.vpPages.setCurrentItem(0, true)
        }
    }

    // region Setup

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLauncher) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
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
        pagerAdapter = HomePagerAdapter(this)
        binding.vpPages.adapter = pagerAdapter
        binding.vpPages.offscreenPageLimit = 1
        binding.vpPages.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = renderPageIndicator()
        })
        binding.vpPages.doOnLayout { pager ->
            pagerAdapter.cellHeight = pager.height / HomeLayout.ROWS
            pagerAdapter.submit(currentState.pages)
        }
    }

    private fun setupDock() {
        dockAdapter = AppIconAdapter(this, showLabel = false)
        binding.rvDock.layoutManager = GridLayoutManager(this, HomeLayout.DOCK_SIZE)
        binding.rvDock.adapter = dockAdapter
        binding.rvDock.itemAnimator = null
        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT, 0) {
            override fun isLongPressDragEnabled(): Boolean = isEditMode

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder,
            ): Boolean {
                dockAdapter.moveItem(viewHolder.bindingAdapterPosition, target.bindingAdapterPosition)
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) onDragStateChanged(true)
            }

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                onDragStateChanged(false)
                onDockReordered(dockAdapter.currentKeys())
            }
        }).attachToRecyclerView(binding.rvDock)
    }

    private fun setupEditBar() {
        binding.btnUndo.setOnClickListener { viewModel.undo() }
        binding.btnRedo.setOnClickListener { viewModel.redo() }
        binding.btnDone.setOnClickListener { viewModel.exitEditMode() }
        binding.btnWallpaper.setOnClickListener {
            val chooser = Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), getString(R.string.launcher_wallpaper))
            safeStartActivity(chooser, R.string.launcher_settings_failed)
        }
        binding.btnSetDefault.setOnClickListener { requestDefaultLauncher() }
    }

    private fun setupSpotlight() {
        spotlightAdapter = AppIconAdapter(this, allowEditBadge = false)
        binding.rvSpotlight.layoutManager = GridLayoutManager(this, HomeLayout.COLUMNS)
        binding.rvSpotlight.adapter = spotlightAdapter
        binding.edtSpotlight.doAfterTextChanged { renderSpotlightResults(it?.toString().orEmpty()) }
        binding.btnCancelSpotlight.setOnClickListener { hideSpotlight() }
        binding.spotlightOverlay.setOnClickListener { hideSpotlight() }
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    binding.spotlightOverlay.visibility == View.VISIBLE -> hideSpotlight()
                    currentState.isEditMode -> viewModel.exitEditMode()
                    binding.vpPages.currentItem != 0 -> binding.vpPages.setCurrentItem(0, true)
                    // Launcher là màn gốc: nút Back không thoát app.
                }
            }
        })
    }

    private fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state ->
            if (isDragging) pendingState = state else render(state)
        }
        collectLifecycleFlow(viewModel.events) { event ->
            when (event) {
                is LauncherEvent.ShowMessage -> showToast(event.messageRes)
            }
        }
    }

    // endregion

    // region Render

    private fun render(state: LauncherUiState) {
        val previous = currentState
        currentState = state

        binding.editBar.visibility = if (state.isEditMode) View.VISIBLE else View.GONE
        binding.btnUndo.isEnabled = state.canUndo
        binding.btnUndo.alpha = if (state.canUndo) 1f else DISABLED_ALPHA
        binding.btnRedo.isEnabled = state.canRedo
        binding.btnRedo.alpha = if (state.canRedo) 1f else DISABLED_ALPHA
        if (state.isEditMode) binding.bannerDefault.visibility = View.GONE else updateDefaultBanner()

        if (previous.pages != state.pages || previous.isEditMode != state.isEditMode ||
            previous.sortedApps != state.sortedApps
        ) {
            pagerAdapter.submit(state.pages)
        }
        if (previous.dock != state.dock || previous.isEditMode != state.isEditMode) {
            (binding.rvDock.layoutManager as? GridLayoutManager)?.spanCount = state.dock.size.coerceAtLeast(1)
            dockAdapter.submit(state.dock)
        }
        renderPageIndicator()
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
        // Ẩn chấm trang khi đang ở Thư viện ứng dụng, giống iOS.
        container.visibility = if (current >= pagerAdapter.homePageCount) View.INVISIBLE else View.VISIBLE
    }

    private fun updateDefaultBanner() {
        val show = !currentState.isEditMode && !DefaultLauncherHelper.isDefaultLauncher(this)
        binding.bannerDefault.visibility = if (show) View.VISIBLE else View.GONE
    }

    // endregion

    // region LauncherHost

    override fun bindIcon(imageView: ImageView, app: LauncherApp) {
        (imageView.getTag(R.id.launcher_icon_job) as? Job)?.cancel()
        imageView.setTag(R.id.launcher_icon_key, app.key)
        val cached = iconProvider.getCached(app.key)
        if (cached != null) {
            imageView.setImageBitmap(cached)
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

    override fun onPageReordered(pageIndex: Int, keys: List<String>) = viewModel.onPageReordered(pageIndex, keys)

    override fun onDockReordered(keys: List<String>) = viewModel.onDockReordered(keys)

    override fun onDragStateChanged(isDragging: Boolean) {
        this.isDragging = isDragging
        binding.vpPages.isUserInputEnabled = !isDragging
        if (!isDragging) {
            pendingState?.let { render(it) }
            pendingState = null
        }
    }

    override fun onEmptyAreaLongPress() {
        if (!currentState.isEditMode) {
            binding.rootLauncher.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            viewModel.enterEditMode()
        }
    }

    override fun onSwipeDown() = showSpotlight()

    override fun buildLibraryItems(query: String): List<LibraryItem> {
        if (query.isNotBlank()) {
            return viewModel.searchApps(query).map { LibraryItem.App(it) }
        }
        return currentState.sortedApps
            .groupBy { categoryTitleRes(it.category) }
            .toSortedMap(compareBy<Int> { categoryOrder(it) })
            .flatMap { (titleRes, apps) ->
                listOf(LibraryItem.Header(getString(titleRes))) + apps.map { LibraryItem.App(it) }
            }
    }

    // endregion

    // region Actions

    private fun showAppMenu(app: LauncherApp, anchor: View) {
        val layout = currentState.layout
        val pageIndex = layout.pageIndexOf(app.key)
        val inDock = layout.isInDock(app.key)
        val onHome = pageIndex >= 0 || inDock

        val popup = PopupMenu(this, anchor)
        val menu = popup.menu
        if (!currentState.isEditMode && onHome) menu.add(Menu.NONE, MENU_EDIT, 0, R.string.launcher_edit_home)
        if (onHome) {
            menu.add(Menu.NONE, MENU_TOGGLE_DOCK, 1,
                if (inDock) R.string.launcher_remove_from_dock else R.string.launcher_add_to_dock)
        }
        if (pageIndex > 0) menu.add(Menu.NONE, MENU_PREV_PAGE, 2, R.string.launcher_move_prev_page)
        if (pageIndex >= 0) menu.add(Menu.NONE, MENU_NEXT_PAGE, 3, R.string.launcher_move_next_page)
        if (onHome) {
            menu.add(Menu.NONE, MENU_REMOVE_HOME, 4, R.string.launcher_remove_from_home)
        } else {
            menu.add(Menu.NONE, MENU_ADD_HOME, 4, R.string.launcher_add_to_home)
        }
        menu.add(Menu.NONE, MENU_APP_INFO, 5, R.string.launcher_app_info)
        menu.add(Menu.NONE, MENU_UNINSTALL, 6, R.string.launcher_uninstall)

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_EDIT -> viewModel.enterEditMode()
                MENU_TOGGLE_DOCK -> viewModel.toggleDock(app.key)
                MENU_PREV_PAGE -> viewModel.moveToPage(app.key, pageIndex - 1)
                MENU_NEXT_PAGE -> viewModel.moveToPage(app.key, pageIndex + 1)
                MENU_REMOVE_HOME -> viewModel.removeFromHome(app.key)
                MENU_ADD_HOME -> viewModel.addToHome(app.key)
                MENU_APP_INFO -> openAppInfo(app)
                MENU_UNINSTALL -> uninstallApp(app)
            }
            true
        }
        popup.show()
    }

    private fun launchApp(app: LauncherApp, anchor: View) {
        val launcherApps = getSystemService(LauncherApps::class.java)
        val bounds = Rect().also { anchor.getGlobalVisibleRect(it) }
        val options = ActivityOptions.makeScaleUpAnimation(anchor, 0, 0, anchor.width, anchor.height).toBundle()
        runCatching {
            launcherApps?.startMainActivity(ComponentName(app.packageName, app.activityName), app.user, bounds, options)
                ?: error("LauncherApps unavailable")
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
        binding.spotlightOverlay.alpha = 0f
        binding.spotlightOverlay.visibility = View.VISIBLE
        binding.spotlightOverlay.animate().alpha(1f).setDuration(SPOTLIGHT_ANIM_MS).start()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            binding.homeContent.setRenderEffect(
                RenderEffect.createBlurEffect(BLUR_RADIUS, BLUR_RADIUS, Shader.TileMode.CLAMP)
            )
        }
        binding.edtSpotlight.requestFocus()
        getSystemService(InputMethodManager::class.java)?.showSoftInput(binding.edtSpotlight, 0)
    }

    private fun hideSpotlight() {
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(binding.edtSpotlight.windowToken, 0)
        binding.spotlightOverlay.animate().alpha(0f).setDuration(SPOTLIGHT_ANIM_MS).withEndAction {
            binding.spotlightOverlay.visibility = View.GONE
        }.start()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) binding.homeContent.setRenderEffect(null)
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

    private fun categoryTitleRes(category: Int): Int = when (category) {
        ApplicationInfo.CATEGORY_GAME -> R.string.launcher_category_games
        ApplicationInfo.CATEGORY_AUDIO -> R.string.launcher_category_audio
        ApplicationInfo.CATEGORY_VIDEO -> R.string.launcher_category_video
        ApplicationInfo.CATEGORY_IMAGE -> R.string.launcher_category_image
        ApplicationInfo.CATEGORY_SOCIAL -> R.string.launcher_category_social
        ApplicationInfo.CATEGORY_NEWS -> R.string.launcher_category_news
        ApplicationInfo.CATEGORY_MAPS -> R.string.launcher_category_maps
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> R.string.launcher_category_productivity
        CATEGORY_ACCESSIBILITY -> R.string.launcher_category_accessibility
        else -> R.string.launcher_category_other
    }

    private fun categoryOrder(titleRes: Int): Int = CATEGORY_ORDER.indexOf(titleRes).let {
        if (it < 0) CATEGORY_ORDER.size else it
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

        const val DISABLED_ALPHA = 0.4f
        const val BLUR_RADIUS = 40f
        const val SPOTLIGHT_ANIM_MS = 180L

        /** ApplicationInfo.CATEGORY_ACCESSIBILITY (API 31); viết số để không lỗi trên máy cũ. */
        const val CATEGORY_ACCESSIBILITY = 8

        val CATEGORY_ORDER = listOf(
            R.string.launcher_category_social,
            R.string.launcher_category_productivity,
            R.string.launcher_category_image,
            R.string.launcher_category_video,
            R.string.launcher_category_audio,
            R.string.launcher_category_games,
            R.string.launcher_category_news,
            R.string.launcher_category_maps,
            R.string.launcher_category_accessibility,
            R.string.launcher_category_other,
        )
    }
}
